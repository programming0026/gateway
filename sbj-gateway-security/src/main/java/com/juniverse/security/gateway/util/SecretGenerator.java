package com.juniverse.security.gateway.util;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * Generates random client secrets.
 *
 * @author Java Universe
 */
public final class SecretGenerator {

	/** Cryptographically strong random number generator. */
	private static final SecureRandom RANDOM = new SecureRandom();

	/**
	 * Instantiates a new secret generator. Not intended to be instantiated.
	 */
	private SecretGenerator() {
		throw new UnsupportedOperationException("Utility class");
	}

	/**
	 * Generates a client secret: 256 random bits encoded as URL safe Base64 without padding.
	 *
	 * @return the secret
	 */
	public static String generate() {
		byte[] bytes = new byte[Constants.CLIENT_SECRET_RANDOM_BYTES];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

}
