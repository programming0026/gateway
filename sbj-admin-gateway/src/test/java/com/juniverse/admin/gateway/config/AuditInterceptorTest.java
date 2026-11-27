package com.juniverse.admin.gateway.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.juniverse.admin.gateway.enums.AuditAction;
import com.juniverse.admin.gateway.service.AuditLogService;

/**
 * Tests for {@link AuditInterceptor}.
 */
public class AuditInterceptorTest {

	private AuditLogService auditLogService;

	private AuditInterceptor interceptor;

	@BeforeEach
	public void setUp() {
		auditLogService = mock(AuditLogService.class);
		interceptor = new AuditInterceptor(auditLogService);
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("admin", "n/a"));
	}

	@AfterEach
	public void tearDown() {
		SecurityContextHolder.clearContext();
	}

	private MockHttpServletRequest request(String method, String uri) {
		MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
		request.setRemoteAddr("172.18.0.1");
		return request;
	}

	private MockHttpServletResponse response(int status) {
		MockHttpServletResponse response = new MockHttpServletResponse();
		response.setStatus(status);
		return response;
	}

	@Test
	public void recordsAnUpdateWithTheIdOfThePath() {
		interceptor.afterCompletion(request("PUT", "/api/admin/gateway/rate-limits/7"), response(200), null, null);

		verify(auditLogService).record("admin", AuditAction.UPDATE, "rate-limits", "7", "172.18.0.1");
	}

	@Test
	public void recordsADeletion() {
		interceptor.afterCompletion(request("DELETE", "/api/admin/gateway/routes/3"), response(204), null, null);

		verify(auditLogService).record("admin", AuditAction.DELETE, "routes", "3", "172.18.0.1");
	}

	@Test
	public void takesTheIdOfACreatedItemFromTheLocationHeader() {
		MockHttpServletResponse response = response(201);
		response.setHeader("Location", "http://localhost:9090/api/admin/gateway/api-keys/42");

		interceptor.afterCompletion(request("POST", "/api/admin/gateway/api-keys"), response, null, null);

		verify(auditLogService).record("admin", AuditAction.CREATE, "api-keys", "42", "172.18.0.1");
	}

	@Test
	public void ignoresReadsFailuresAndRequestsOutsideTheApi() {
		interceptor.afterCompletion(request("GET", "/api/admin/gateway/routes"), response(200), null, null);
		interceptor.afterCompletion(request("PUT", "/api/admin/gateway/routes/1"), response(400), null, null);
		interceptor.afterCompletion(request("PUT", "/api/admin/gateway/routes/1"), response(500), null, null);
		interceptor.afterCompletion(request("POST", "/api/admin/gateway/routes"), response(201), null,
				new IllegalStateException("boom"));
		interceptor.afterCompletion(request("POST", "/other/thing"), response(201), null, null);

		verify(auditLogService, never()).record(any(), any(), any(), any(), any());
	}

	@Test
	public void recordsAnUnknownActorWhenThereIsNoAuthentication() {
		SecurityContextHolder.clearContext();

		interceptor.afterCompletion(request("DELETE", "/api/admin/gateway/routes/3"), response(204), null, null);

		verify(auditLogService).record("unknown", AuditAction.DELETE, "routes", "3", "172.18.0.1");
	}
}
