package com.juniverse.security.gateway.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Hashing helpers. The hash must match the one computed by sbj-gateway when it
 * validates an API key.
 *
 * @author Java Universe
 */
public final class HashUtils {

	/**
	 * Instantiates a new hash utils. Not intended to be instantiated.
	 */
	private HashUtils() {
		throw new UnsupportedOperationException("Utility class");
	}

	/**
	 * Computes the lowercase hexadecimal SHA-256 hash of a text.
	 *
	 * @param value the text
	 * @return the hash
	 */
	public static String sha256Hex(String value) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 is not available", e);
		}
	}

}
