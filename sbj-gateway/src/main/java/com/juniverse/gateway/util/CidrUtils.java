package com.juniverse.gateway.util;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Pattern;

import com.juniverse.gateway.dto.CidrDto;

/**
 * CIDR parsing and matching. Only IP literals are accepted: a host name is
 * never resolved, because the text may come from a client controlled header.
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
	 * Parses an IP address literal. An IPv6 scope id ({@code %eth0}) is ignored.
	 *
	 * @param text the text
	 * @return the address, or empty if the text is not an IP literal
	 */
	public static Optional<InetAddress> parseIp(String text) {
		if (text == null) {
			return Optional.empty();
		}
		String value = text.trim();
		int scope = value.indexOf('%');
		if (scope >= 0) {
			value = value.substring(0, scope);
		}
		boolean literal = IPV4.matcher(value).matches() || (value.contains(":") && IPV6_CHARS.matcher(value).matches());
		if (!literal) {
			return Optional.empty();
		}
		try {
			return Optional.of(InetAddress.getByName(value));
		} catch (UnknownHostException e) {
			return Optional.empty();
		}
	}

	/**
	 * Parses a CIDR range such as {@code 10.0.0.0/8} or {@code 2001:db8::/32}.
	 * A plain IP address is a range with a single address.
	 *
	 * @param text the text
	 * @return the range, or empty if the text is not valid
	 */
	public static Optional<CidrDto> parseCidr(String text) {
		if (text == null) {
			return Optional.empty();
		}
		String[] parts = text.trim().split("/", -1);
		if (parts.length > 2) {
			return Optional.empty();
		}
		Optional<InetAddress> address = parseIp(parts[0]);
		if (address.isEmpty()) {
			return Optional.empty();
		}

		byte[] bytes = address.get().getAddress();
		int maxPrefix = bytes.length * 8;
		int prefix = maxPrefix;
		if (parts.length == 2) {
			try {
				prefix = Integer.parseInt(parts[1]);
			} catch (NumberFormatException e) {
				return Optional.empty();
			}
			if (prefix < 0 || prefix > maxPrefix) {
				return Optional.empty();
			}
		}

		try {
			return Optional.of(new CidrDto(InetAddress.getByAddress(mask(bytes, prefix)), prefix));
		} catch (UnknownHostException e) {
			return Optional.empty();
		}
	}

	/**
	 * Checks whether an address belongs to a range. IPv4 and IPv6 never match each other.
	 *
	 * @param cidr    the range
	 * @param address the address
	 * @return {@code true} if the address is inside the range
	 */
	public static boolean contains(CidrDto cidr, InetAddress address) {
		byte[] network = cidr.network().getAddress();
		byte[] candidate = address.getAddress();
		if (network.length != candidate.length) {
			return false;
		}
		return Arrays.equals(network, mask(candidate, cidr.prefixLength()));
	}

	/**
	 * Clears the bits after the prefix.
	 *
	 * @param address the address bytes
	 * @param prefix  the prefix length
	 * @return a masked copy
	 */
	private static byte[] mask(byte[] address, int prefix) {
		byte[] masked = address.clone();
		for (int i = 0; i < masked.length; i++) {
			int bitsInByte = Math.max(0, Math.min(8, prefix - i * 8));
			int byteMask = bitsInByte == 0 ? 0 : (0xFF << (8 - bitsInByte)) & 0xFF;
			masked[i] = (byte) (masked[i] & byteMask);
		}
		return masked;
	}

}
