package com.juniverse.gateway.util;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Correlation id of a request: the one the client sent when it is safe, otherwise a new one.
 *
 * @author Java Universe
 */
public final class CorrelationIdUtils {

	/** Accepted ids: short and without characters that could forge log lines or headers. */
	private static final Pattern VALID = Pattern.compile("^[A-Za-z0-9._-]{1,64}$");

	private CorrelationIdUtils() {
	}

	/**
	 * Tells whether the id sent by the client can be used as it is.
	 *
	 * @param value the header value, may be null
	 * @return true when valid
	 */
	public static boolean isValid(String value) {
		return value != null && VALID.matcher(value).matches();
	}

	/**
	 * Returns the id to use for the request.
	 *
	 * @param received the header value sent by the client, may be null
	 * @return the received id when valid, else a random UUID
	 */
	public static String resolve(String received) {
		return isValid(received) ? received : UUID.randomUUID().toString();
	}
}
