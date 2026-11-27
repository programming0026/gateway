package com.juniverse.security.gateway.util;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * Generates random API keys.
 *
 * @author Java Universe
 */
public final class ApiKeyGenerator {

	/** Cryptographically strong random number generator. */
	private static final SecureRandom RANDOM = new SecureRandom();

	/**
	 * Instantiates a new API key generator. Not intended to be instantiated.
	 */
	private ApiKeyGenerator() {
		throw new UnsupportedOperationException("Utility class");
	}

	/**
	 * Generates an API key: a fixed prefix followed by 256 random bits encoded
	 * as URL safe Base64 without padding.
	 *
	 * @return the API key
	 */
	public static String generate() {
		byte[] bytes = new byte[Constants.API_KEY_RANDOM_BYTES];
		RANDOM.nextBytes(bytes);
		return Constants.API_KEY_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

}
