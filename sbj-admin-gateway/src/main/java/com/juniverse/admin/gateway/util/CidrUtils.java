package com.juniverse.admin.gateway.util;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.regex.Pattern;

/**
 * CIDR validation. Only IP literals are accepted: a host name is never
 * resolved. It accepts the same notation that sbj-gateway understands.
 *
 * @author Java Universe
 */
public final class CidrUtils {

	/** Strict dotted decimal IPv4 literal. */
	private static final Pattern IPV4 = Pattern
			.compile("^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$");

	/** Characters allowed in an IPv6 literal (it must also contain a colon). */
	private static final Pattern IPV6_CHARS = Pattern.compile("^[0-9a-fA-F:.]+$");

	/**
	 * Instantiates a new CIDR utils. Not intended to be instantiated.
	 */
	private CidrUtils() {
		throw new UnsupportedOperationException("Utility class");
	}

	/**
	 * Checks whether a text is an IP address or a CIDR range such as
	 * {@code 10.0.0.0/8} or {@code 2001:db8::/32}.
	 *
	 * @param text the text
	 * @return {@code true} if it is valid
	 */
	public static boolean isValidCidr(String text) {
		if (text == null) {
			return false;
		}
		String[] parts = text.trim().split("/", -1);
		if (parts.length > 2) {
			return false;
		}
		InetAddress address = parseIp(parts[0]);
		if (address == null) {
			return false;
		}
		if (parts.length == 1) {
			return true;
		}
		try {
			int prefix = Integer.parseInt(parts[1]);
			return prefix >= 0 && prefix <= address.getAddress().length * 8;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	/**
	 * Parses an IP literal.
	 *
	 * @param text the text
	 * @return the address, or null if the text is not an IP literal
	 */
	private static InetAddress parseIp(String text) {
		boolean literal = IPV4.matcher(text).matches() || (text.contains(":") && IPV6_CHARS.matcher(text).matches());
		if (!literal) {
			return null;
		}
		try {
			return InetAddress.getByName(text);
		} catch (UnknownHostException e) {
			return null;
		}
	}

}
