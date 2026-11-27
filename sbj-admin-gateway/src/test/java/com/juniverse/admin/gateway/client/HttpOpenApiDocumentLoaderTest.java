package com.juniverse.admin.gateway.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.juniverse.admin.gateway.exception.ServicioException;
import com.sun.net.httpserver.HttpServer;

/**
 * Tests for {@link HttpOpenApiDocumentLoader} against a local server.
 */
public class HttpOpenApiDocumentLoaderTest {

	private HttpServer server;

	private String base;

	@BeforeEach
	public void setUp() throws Exception {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/ok", exchange -> reply(exchange, 200, "{\"openapi\":\"3.0.0\"}"));
		server.createContext("/missing", exchange -> reply(exchange, 404, "no"));
		server.createContext("/redirect", exchange -> {
			exchange.getResponseHeaders().add("Location", "http://169.254.169.254/latest/meta-data");
			exchange.sendResponseHeaders(302, -1);
			exchange.close();
		});
		server.createContext("/big", exchange -> reply(exchange, 200, "x".repeat(5_000_001)));
		server.start();
		base = "http://127.0.0.1:" + server.getAddress().getPort();
	}

	@AfterEach
	public void tearDown() {
		server.stop(0);
	}

	private static void reply(com.sun.net.httpserver.HttpExchange exchange, int status, String body) throws java.io.IOException {
		byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
		exchange.sendResponseHeaders(status, bytes.length);
		exchange.getResponseBody().write(bytes);
		exchange.close();
	}

	@Test
	public void downloadsADocumentFromAnAllowedHost() {
		assertEquals("{\"openapi\":\"3.0.0\"}", new HttpOpenApiDocumentLoader(true).load(base + "/ok"));
	}

	@Test
	public void refusesLoopbackAddressesUnlessThePrivateHostsAreAllowed() {
		assertThrows(ServicioException.class, () -> new HttpOpenApiDocumentLoader(false).load(base + "/ok"));
	}

	@Test
	public void failsWhenTheServerAnswersAnError() {
		assertThrows(ServicioException.class, () -> new HttpOpenApiDocumentLoader(true).load(base + "/missing"));
	}

	@Test
	public void neverFollowsARedirect() {
		ServicioException error = assertThrows(ServicioException.class,
				() -> new HttpOpenApiDocumentLoader(true).load(base + "/redirect"));

		org.junit.jupiter.api.Assertions.assertTrue(error.getMessage().contains("302"));
	}

	@Test
	public void refusesADocumentBiggerThanTheLimit() {
		assertThrows(ServicioException.class, () -> new HttpOpenApiDocumentLoader(true).load(base + "/big"));
	}
}
