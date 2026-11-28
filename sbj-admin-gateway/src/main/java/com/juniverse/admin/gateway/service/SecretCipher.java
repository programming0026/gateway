package com.juniverse.admin.gateway.service;

/**
 * Encrypts the secrets that are stored in the database (the JWT keys of {@code route_security}), so that
 * somebody who can read the database cannot read them. It is reversible on purpose: the gateway needs the
 * original HS256 secret to check the signature of every token, which a hash could not give.
 * <p>
 * The same password must be used by sbj-admin-gateway (encrypts) and sbj-gateway (decrypts).
 *
 * @author Java Universe
 */
public interface SecretCipher {

	/**
	 * Encrypts a secret. The result has the prefix {@code enc:v1:} followed by Base64 text, and it is different
	 * every time (random initialization vector).
	 *
	 * @param plain the secret
	 * @return the encrypted text to store
	 */
	String encrypt(String plain);

	/**
	 * Gives the secret back. A value that is not encrypted (an old row, saved before the encryption existed) is
	 * returned as it is.
	 *
	 * @param stored the stored text
	 * @return the secret
	 * @throws IllegalStateException if the text cannot be decrypted (another password or it was changed)
	 */
	String decrypt(String stored);

	/**
	 * Tells whether a stored text is already encrypted.
	 *
	 * @param stored the stored text, may be null
	 * @return {@code true} if it has the encrypted format
	 */
	boolean isEncrypted(String stored);

}
