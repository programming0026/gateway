package com.juniverse.admin.gateway.config;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.juniverse.admin.gateway.client.GatewayRefreshClient;

/**
 * Tests for {@link ConfigRefreshInterceptor}.
 */
public class ConfigRefreshInterceptorTest {

	private GatewayRefreshClient client;

	private ConfigRefreshInterceptor interceptor;

	@BeforeEach
	public void setUp() {
		client = mock(GatewayRefreshClient.class);
		interceptor = new ConfigRefreshInterceptor(client);
	}

	private void run(String method, String uri, int status, Exception error) {
		MockHttpServletResponse response = new MockHttpServletResponse();
		response.setStatus(status);
		interceptor.afterCompletion(new MockHttpServletRequest(method, uri), response, null, error);
	}

	@Test
	public void refreshesAfterAChangeOfACachedRule() {
		run("POST", "/api/admin/gateway/rate-limits", 201, null);
		run("PUT", "/api/admin/gateway/ip-range-rules/3", 200, null);
		run("DELETE", "/api/admin/gateway/route-securities/2", 204, null);
		run("PUT", "/api/admin/gateway/required-headers/1", 200, null);

		verify(client, times(4)).refreshRoutes();
	}

	@Test
	public void doesNotRefreshForReadsFailuresOrResourcesTheGatewayDoesNotCache() {
		run("GET", "/api/admin/gateway/rate-limits", 200, null);
		run("PUT", "/api/admin/gateway/rate-limits/1", 400, null);
		run("PUT", "/api/admin/gateway/rate-limits/1", 200, new IllegalStateException("boom"));
		run("POST", "/api/admin/gateway/api-keys", 201, null);
		// routes and CORS rules refresh through their own event
		run("POST", "/api/admin/gateway/routes", 201, null);
		run("POST", "/api/admin/gateway/cors-rules", 201, null);
		run("POST", "/other/rate-limits", 201, null);

		verify(client, never()).refreshRoutes();
	}

	@Test
	public void aFailureOfTheGatewayDoesNotReachTheCaller() {
		doThrow(new IllegalStateException("gateway down")).when(client).refreshRoutes();

		run("PUT", "/api/admin/gateway/rate-limits/1", 200, null);

		verify(client).refreshRoutes();
	}
}
