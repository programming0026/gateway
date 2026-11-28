package com.juniverse.admin.gateway.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.juniverse.admin.gateway.util.Constants;

/**
 * {@link SecretCipher} with AES-256 in GCM mode: it hides the secret and it detects any change to the stored
 * text. The key comes from {@code admin.security.jwt-key-encryption-password} (environment variable
 * {@code JWT_KEY_ENCRYPTION_PASSWORD}) through PBKDF2, and it is never stored. The application does not start
 * without that password.
 * <p>
 * Format: {@code enc:v1:} + Base64( 12 random bytes of IV + ciphertext + 16 bytes of authentication tag ).
 * It is a copy of the class of sbj-gateway: keep them in sync.
 *
 * @author Java Universe
 */
@Service
public class AesGcmSecretCipher implements SecretCipher {

	/** The encryption key. */
	private final SecretKey key;

	/** Source of the random initialization vectors. */
	private final SecureRandom random = new SecureRandom();

	/**
	 * Creates the cipher.
	 *
	 * @param password the password the key is derived from
	 * @throws IllegalStateException if there is no password
	 */
	public AesGcmSecretCipher(@Value("${admin.security.jwt-key-encryption-password:}") String password) {
		if (!StringUtils.hasText(password)) {
			throw new IllegalStateException(Constants.JWT_KEY_PASSWORD_MISSING_MESSAGE);
		}
		this.key = deriveKey(password);
	}

	/**
	 * Encrypts a secret.
	 *
	 * @param plain the secret
	 * @return the encrypted text to store
	 */
	@Override
	public String encrypt(String plain) {
		try {
			byte[] iv = new byte[Constants.SECRET_IV_BYTES];
			random.nextBytes(iv);
			Cipher cipher = Cipher.getInstance(Constants.SECRET_CIPHER_TRANSFORMATION);
			cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(Constants.SECRET_TAG_BITS, iv));
			byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
			byte[] joined = new byte[iv.length + encrypted.length];
			System.arraycopy(iv, 0, joined, 0, iv.length);
			System.arraycopy(encrypted, 0, joined, iv.length, encrypted.length);
			return Constants.ENCRYPTED_SECRET_PREFIX + Base64.getEncoder().encodeToString(joined);
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(Constants.SECRET_CANNOT_BE_ENCRYPTED_MESSAGE, e);
		}
	}

	/**
	 * Gives the secret back; a text that is not encrypted is returned as it is.
	 *
	 * @param stored the stored text
	 * @return the secret
	 */
	@Override
	public String decrypt(String stored) {
		if (!isEncrypted(stored)) {
			return stored;
		}
		try {
			byte[] joined = Base64.getDecoder().decode(stored.substring(Constants.ENCRYPTED_SECRET_PREFIX.length()));
			Cipher cipher = Cipher.getInstance(Constants.SECRET_CIPHER_TRANSFORMATION);
			cipher.init(Cipher.DECRYPT_MODE, key,
					new GCMParameterSpec(Constants.SECRET_TAG_BITS, joined, 0, Constants.SECRET_IV_BYTES));
			return new String(cipher.doFinal(joined, Constants.SECRET_IV_BYTES, joined.length - Constants.SECRET_IV_BYTES),
					StandardCharsets.UTF_8);
		} catch (GeneralSecurityException | IllegalArgumentException e) {
			// Never put the stored text in the message: it is a secret
			throw new IllegalStateException(Constants.SECRET_CANNOT_BE_DECRYPTED_MESSAGE, e);
		}
	}

	/**
	 * Tells whether a stored text is already encrypted.
	 *
	 * @param stored the stored text, may be null
	 * @return {@code true} if it has the encrypted format
	 */
	@Override
	public boolean isEncrypted(String stored) {
		return stored != null && stored.startsWith(Constants.ENCRYPTED_SECRET_PREFIX);
	}

	/**
	 * Derives the AES key from the password.
	 *
	 * @param password the password
	 * @return the key
	 */
	private static SecretKey deriveKey(String password) {
		try {
			PBEKeySpec spec = new PBEKeySpec(password.toCharArray(),
					Constants.SECRET_KEY_SALT.getBytes(StandardCharsets.UTF_8), Constants.SECRET_KEY_ITERATIONS,
					Constants.SECRET_KEY_BITS);
			byte[] bytes = SecretKeyFactory.getInstance(Constants.SECRET_KEY_DERIVATION).generateSecret(spec).getEncoded();
			return new SecretKeySpec(bytes, Constants.SECRET_KEY_ALGORITHM);
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(Constants.SECRET_CANNOT_BE_ENCRYPTED_MESSAGE, e);
		}
	}

}
