package com.juniverse.security.gateway.util;

/**
 * Text helpers.
 *
 * @author Java Universe
 */
public final class TextUtils {

	/**
	 * Instantiates a new text utils. Not intended to be instantiated.
	 */
	private TextUtils() {
		throw new UnsupportedOperationException("Utility class");
	}

	/**
	 * Trims a text and turns a blank one into null.
	 *
	 * @param value the text (may be null)
	 * @return the trimmed text, or null if it is null or blank
	 */
	public static String blankToNull(String value) {
		if (value == null) {
			return null;
		}
		String trimmed = value.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}

}
