package com.juniverse.security.gateway.security;

import java.security.interfaces.RSAPublicKey;

import com.nimbusds.jose.jwk.RSAKey;

/**
 * Provides the RSA key pair that signs the access tokens.
 *
 * @author Java Universe
 */
public interface SigningKeyService {

	/**
	 * Gets the signing key, including the private part.
	 *
	 * @return the key
	 */
	RSAKey signingKey();

	/**
	 * Gets the public key that verifies the tokens.
	 *
	 * @return the public key
	 */
	RSAPublicKey publicKey();

	/**
	 * Gets the key id (the kid header of the tokens).
	 *
	 * @return the key id
	 */
	String keyId();

	/**
	 * Gets the public key in PEM format (X.509 SubjectPublicKeyInfo), the format that the
	 * gateway stores as the JWT key of a route.
	 *
	 * @return the PEM text
	 */
	String publicKeyPem();

}
