package com.juniverse.admin.gateway.client;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.juniverse.admin.gateway.enums.RouteChangeType;
import com.juniverse.admin.gateway.event.RouteChangedEvent;
import com.juniverse.admin.gateway.listener.GatewayRefreshListener;
import com.sun.net.httpserver.HttpServer;

/**
 * Unit tests for {@link RestClientGatewayRefreshClient} and {@link GatewayRefreshListener}.
 */
public class GatewayRefreshTest {

	private static HttpServer server(int status, AtomicReference<String> method, AtomicReference<String> path,
			AtomicInteger calls) throws Exception {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			method.set(exchange.getRequestMethod());
			path.set(exchange.getRequestURI().getPath());
			calls.incrementAndGet();
			exchange.sendResponseHeaders(status, -1);
			exchange.close();
		});
		server.start();
		return server;
	}

	@Test
	public void clientPostsToTheConfiguredUrl() throws Exception {
		AtomicReference<String> method = new AtomicReference<>();
		AtomicReference<String> path = new AtomicReference<>();
		AtomicInteger calls = new AtomicInteger();
		HttpServer server = server(200, method, path, calls);
		try {
			String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/actuator/gateway/refresh";

			new RestClientGatewayRefreshClient(url).refreshRoutes();

			assertEquals("POST", method.get());
			assertEquals("/actuator/gateway/refresh", path.get());
			assertEquals(1, calls.get());
		} finally {
			server.stop(0);
		}
	}

	@Test
	public void clientFailsWhenTheGatewayRejectsTheRequest() throws Exception {
		AtomicInteger calls = new AtomicInteger();
		HttpServer server = server(500, new AtomicReference<>(), new AtomicReference<>(), calls);
		try {
			RestClientGatewayRefreshClient client = new RestClientGatewayRefreshClient(
					"http://127.0.0.1:" + server.getAddress().getPort() + "/refresh");

			assertThrows(RuntimeException.class, client::refreshRoutes);
		} finally {
			server.stop(0);
		}
	}

	@Test
	public void clientDoesNothingWithoutAUrl() {
		assertDoesNotThrow(() -> new RestClientGatewayRefreshClient("").refreshRoutes());
		assertDoesNotThrow(() -> new RestClientGatewayRefreshClient("   ").refreshRoutes());
	}

	@Test
	public void listenerAsksTheGatewayToRefresh() {
		GatewayRefreshClient client = mock(GatewayRefreshClient.class);

		new GatewayRefreshListener(client).onRouteChanged(new RouteChangedEvent(1L, RouteChangeType.CREATED));

		verify(client).refreshRoutes();
	}

	@Test
	public void listenerSwallowsGatewayFailures() {
		GatewayRefreshClient client = mock(GatewayRefreshClient.class);
		doThrow(new IllegalStateException("gateway down")).when(client).refreshRoutes();

		assertDoesNotThrow(
				() -> new GatewayRefreshListener(client).onRouteChanged(new RouteChangedEvent(1L, RouteChangeType.DELETED)));
		verify(client).refreshRoutes();
	}

}
