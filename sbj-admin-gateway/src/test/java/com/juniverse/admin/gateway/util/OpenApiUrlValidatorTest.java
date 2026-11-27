package com.juniverse.admin.gateway.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.InetAddress;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.juniverse.admin.gateway.exception.ServicioException;

/**
 * Tests for {@link OpenApiUrlValidator}.
 */
public class OpenApiUrlValidatorTest {

	private static Function<String, InetAddress[]> resolving(String ip) {
		return host -> {
			try {
				return new InetAddress[] { InetAddress.getByName(ip) };
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		};
	}

	private static void assertRejected(String url, boolean allowPrivate, String ip) {
		ServicioException error = assertThrows(ServicioException.class,
				() -> OpenApiUrlValidator.validate(url, allowPrivate, resolving(ip)));
		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
	}

	@Test
	public void allowsAPublicHttpAndHttpsAddress() {
		assertEquals("example.com", OpenApiUrlValidator.validate("https://example.com/v3/api-docs", false, resolving("93.184.216.34")).getHost());
		assertEquals("example.com", OpenApiUrlValidator.validate(" http://example.com/x ", false, resolving("93.184.216.34")).getHost());
	}

	@Test
	public void rejectsOtherSchemesCredentialsAndMalformedUrls() {
		assertRejected("file:///etc/passwd", true, "93.184.216.34");
		assertRejected("ftp://example.com/a", true, "93.184.216.34");
		assertRejected("https://user:pass@example.com/a", true, "93.184.216.34");
		assertRejected("not a url", true, "93.184.216.34");
		assertRejected("/relative/path", true, "93.184.216.34");
	}

	@Test
	public void rejectsPrivateAndLoopbackAddressesByDefault() {
		assertRejected("http://internal/a", false, "127.0.0.1");
		assertRejected("http://internal/a", false, "10.1.2.3");
		assertRejected("http://internal/a", false, "192.168.0.5");
		assertRejected("http://internal/a", false, "172.18.0.4");
		assertRejected("http://internal/a", false, "::1");
		assertRejected("http://internal/a", false, "fd00::1");
	}

	@Test
	public void allowsPrivateAddressesWhenTheInstallationAllowsThem() {
		OpenApiUrlValidator.validate("http://orders:8080/v3/api-docs", true, resolving("172.18.0.4"));
		OpenApiUrlValidator.validate("http://localhost:8080/v3/api-docs", true, resolving("127.0.0.1"));
	}

	@Test
	public void neverAllowsTheMetadataServiceOrTheUnspecifiedAddress() {
		assertRejected("http://metadata/a", true, "169.254.169.254");
		assertRejected("http://metadata/a", false, "169.254.169.254");
		assertRejected("http://zero/a", true, "0.0.0.0");
		assertRejected("http://multicast/a", true, "224.0.0.1");
	}

	@Test
	public void rejectsAHostThatCannotBeResolved() {
		ServicioException error = assertThrows(ServicioException.class, () -> OpenApiUrlValidator
				.validate("http://nope/a", true, host -> {
					throw new IllegalArgumentException("unknown host");
				}));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
	}

	@Test
	public void rejectsAHostWhenAnyOfItsAddressesIsNotAllowed() {
		Function<String, InetAddress[]> mixed = host -> {
			try {
				return new InetAddress[] { InetAddress.getByName("93.184.216.34"), InetAddress.getByName("127.0.0.1") };
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		};

		assertThrows(ServicioException.class, () -> OpenApiUrlValidator.validate("http://rebinding/a", false, mixed));
	}
}
