package com.juniverse.admin.gateway.util;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.function.Function;

import com.juniverse.admin.gateway.exception.ServicioException;

/**
 * Decides whether the administration API may download an OpenAPI document from a URL. The address is
 * checked because the service would otherwise download anything the server can reach (SSRF): only
 * http and https, and no loopback, private or link-local addresses unless the installation allows
 * private hosts (the usual case for services in the same network). The address of the cloud metadata
 * service (link-local) is never allowed.
 *
 * @author Java Universe
 */
public final class OpenApiUrlValidator {

	private OpenApiUrlValidator() {
	}

	/**
	 * Validates the URL; it fails with a 400 when it must not be downloaded.
	 *
	 * @param url               the URL
	 * @param allowPrivateHosts whether loopback and private addresses are allowed
	 * @param resolver          resolves a host name to its addresses
	 * @return the parsed URI
	 */
	public static URI validate(String url, boolean allowPrivateHosts, Function<String, InetAddress[]> resolver) {
		URI uri;
		try {
			uri = URI.create(url.trim());
		} catch (IllegalArgumentException e) {
			throw ServicioException.badRequest(Constants.OPENAPI_URL_INVALID_MESSAGE);
		}
		String scheme = uri.getScheme();
		if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
				|| uri.getHost() == null || uri.getUserInfo() != null) {
			throw ServicioException.badRequest(Constants.OPENAPI_URL_INVALID_MESSAGE);
		}
		InetAddress[] addresses;
		try {
			addresses = resolver.apply(uri.getHost());
		} catch (RuntimeException e) {
			throw ServicioException.badRequest(Constants.OPENAPI_HOST_UNKNOWN_MESSAGE);
		}
		for (InetAddress address : addresses) {
			boolean neverAllowed = address.isAnyLocalAddress() || address.isLinkLocalAddress()
					|| address.isMulticastAddress();
			boolean privateAddress = address.isLoopbackAddress() || address.isSiteLocalAddress()
					|| isUniqueLocal(address);
			if (neverAllowed || (privateAddress && !allowPrivateHosts)) {
				throw ServicioException.badRequest(Constants.OPENAPI_HOST_NOT_ALLOWED_MESSAGE);
			}
		}
		return uri;
	}

	/**
	 * The default resolver.
	 *
	 * @param host the host name
	 * @return its addresses
	 */
	public static InetAddress[] resolve(String host) {
		try {
			return InetAddress.getAllByName(host);
		} catch (UnknownHostException e) {
			throw new IllegalArgumentException(e);
		}
	}

	/** IPv6 unique local addresses (fc00::/7) are the private ones of IPv6. */
	private static boolean isUniqueLocal(InetAddress address) {
		byte[] bytes = address.getAddress();
		return bytes.length == 16 && (bytes[0] & 0xFE) == 0xFC;
	}
}
