package com.juniverse.gateway.util;

import java.text.ParseException;

import com.nimbusds.jwt.SignedJWT;

/**
 * Builds the identity of an authenticated caller, used to rate limit it independently of its IP.
 * The identity never contains the credential itself.
 *
 * @author Java Universe
 */
public final class IdentityUtils {

	/** Prefix of the identity of an API key. */
	private static final String API_KEY_PREFIX = "key:";

	/** Prefix of the identity of a JWT. */
	private static final String JWT_PREFIX = "jwt:";

	/** Characters of the key hash kept in the identity (128 bits are plenty to tell keys apart). */
	private static final int HASH_LENGTH = 32;

	private IdentityUtils() {
	}

	/**
	 * Identity of an API key: a prefix of its SHA-256 hash.
	 *
	 * @param rawApiKey the key as sent by the client
	 * @return the identity
	 */
	public static String ofApiKey(String rawApiKey) {
		return API_KEY_PREFIX + HashUtils.sha256Hex(rawApiKey).substring(0, HASH_LENGTH);
	}

	/**
	 * Identity of a JWT that was already verified: its subject (the client id for tokens of
	 * sbj-gateway-security).
	 *
	 * @param token the compact serialized JWT
	 * @return the identity, or {@code null} when the token has no subject
	 */
	public static String ofJwt(String token) {
		try {
			String subject = SignedJWT.parse(token).getJWTClaimsSet().getSubject();
			return subject == null || subject.isBlank() ? null : JWT_PREFIX + subject;
		} catch (ParseException e) {
			return null;
		}
	}
}
