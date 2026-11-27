package com.juniverse.security.gateway.security;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.encrypt.Encryptors;
import org.springframework.security.crypto.encrypt.TextEncryptor;
import org.springframework.security.crypto.keygen.KeyGenerators;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.juniverse.security.gateway.model.SigningKey;
import com.juniverse.security.gateway.repository.SigningKeyRepository;
import com.juniverse.security.gateway.util.Constants;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;

import lombok.extern.slf4j.Slf4j;

/**
 * Default {@link SigningKeyService}. The RSA key pair is generated the first time the application
 * starts and kept in the database so every restart (and every instance) signs with the same key,
 * the one that was configured in the gateway. The private key is stored encrypted (AES-256) with a
 * key derived from {@code security.signing-key.password}; without that password the key cannot be
 * read, so it must not be changed.
 *
 * @author Java Universe
 */
@Service
@Slf4j
public class SigningKeyServiceImpl implements SigningKeyService {

	/** The signing key, with its private part. */
	private final RSAKey rsaKey;

	/** The public key in PEM format. */
	private final String publicKeyPem;

	/**
	 * Loads the signing key, creating it if there is none.
	 *
	 * @param repository the signing key repository
	 * @param password   the password that protects the private key
	 */
	public SigningKeyServiceImpl(SigningKeyRepository repository,
			@Value("${security.signing-key.password}") String password) {
		if (!StringUtils.hasText(password)) {
			throw new IllegalStateException(
					"The password of the signing key is not configured: set SIGNING_KEY_PASSWORD");
		}
		SigningKey stored = repository.findFirstByActiveTrueOrderByCreationDatetimeDesc()
				.orElseGet(() -> createKey(repository, password));
		this.rsaKey = toRsaKey(stored, password);
		this.publicKeyPem = toPem(stored.getPublicKey());
	}

	@Override
	public RSAKey signingKey() {
		return rsaKey;
	}

	@Override
	public RSAPublicKey publicKey() {
		try {
			return rsaKey.toRSAPublicKey();
		} catch (com.nimbusds.jose.JOSEException e) {
			throw new IllegalStateException("The public key cannot be read", e);
		}
	}

	@Override
	public String keyId() {
		return rsaKey.getKeyID();
	}

	@Override
	public String publicKeyPem() {
		return publicKeyPem;
	}

	/**
	 * Generates and stores a new key pair. If another instance did it first, that one is used.
	 *
	 * @param repository the repository
	 * @param password   the password that protects the private key
	 * @return the stored key
	 */
	private SigningKey createKey(SigningKeyRepository repository, String password) {
		try {
			KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
			generator.initialize(Constants.RSA_KEY_BITS);
			KeyPair pair = generator.generateKeyPair();

			String salt = KeyGenerators.string().generateKey();
			TextEncryptor encryptor = Encryptors.delux(password, salt);
			SigningKey key = new SigningKey();
			key.setKeyId(Constants.FIRST_KEY_ID);
			key.setPublicKey(Base64.getEncoder().encodeToString(pair.getPublic().getEncoded()));
			key.setPrivateKeyEncrypted(
					encryptor.encrypt(Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded())));
			key.setSalt(salt);
			log.info("Generating the signing key {}", key.getKeyId());
			return repository.saveAndFlush(key);
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("The signing key cannot be generated", e);
		} catch (DataIntegrityViolationException e) {
			log.info("Another instance created the signing key first; using it");
			return repository.findFirstByActiveTrueOrderByCreationDatetimeDesc().orElseThrow(() -> e);
		}
	}

	/**
	 * Decrypts a stored key.
	 *
	 * @param stored   the stored key
	 * @param password the password that protects the private key
	 * @return the key with its private part
	 */
	private RSAKey toRsaKey(SigningKey stored, String password) {
		try {
			TextEncryptor encryptor = Encryptors.delux(password, stored.getSalt());
			byte[] privateBytes = Base64.getDecoder().decode(encryptor.decrypt(stored.getPrivateKeyEncrypted()));
			KeyFactory factory = KeyFactory.getInstance("RSA");
			RSAPrivateKey privateKey = (RSAPrivateKey) factory.generatePrivate(new PKCS8EncodedKeySpec(privateBytes));
			RSAPublicKey publicKey = (RSAPublicKey) factory
					.generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(stored.getPublicKey())));
			return new RSAKey.Builder(publicKey).privateKey(privateKey).keyID(stored.getKeyId())
					.keyUse(KeyUse.SIGNATURE).algorithm(JWSAlgorithm.RS256).build();
		} catch (GeneralSecurityException | RuntimeException e) {
			throw new IllegalStateException("The stored signing key cannot be decrypted: "
					+ "SIGNING_KEY_PASSWORD is not the one used to create it", e);
		}
	}

	/**
	 * Formats a Base64 public key as PEM.
	 *
	 * @param base64 the Base64 encoded X.509 public key
	 * @return the PEM text
	 */
	private String toPem(String base64) {
		return "-----BEGIN PUBLIC KEY-----\n"
				+ Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(Base64.getDecoder().decode(base64))
				+ "\n-----END PUBLIC KEY-----";
	}

}
