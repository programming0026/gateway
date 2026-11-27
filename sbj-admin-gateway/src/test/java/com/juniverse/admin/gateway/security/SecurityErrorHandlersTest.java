package com.juniverse.admin.gateway.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

import com.juniverse.admin.gateway.util.Constants;

import tools.jackson.databind.json.JsonMapper;

/**
 * Unit tests for {@link ApiAuthenticationEntryPoint} and {@link ApiAccessDeniedHandler}.
 */
public class SecurityErrorHandlersTest {

	private final SecurityErrorWriter writer = new SecurityErrorWriter(JsonMapper.builder().build());

	@Test
	public void unauthenticatedRequestGets401WithoutTheBasicChallenge() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/admin/gateway/routes");
		MockHttpServletResponse response = new MockHttpServletResponse();

		new ApiAuthenticationEntryPoint(writer).commence(request, response, new BadCredentialsException("bad"));

		assertEquals(401, response.getStatus());
		// A WWW-Authenticate: Basic header would make the browser open its own login dialog
		assertNull(response.getHeader("WWW-Authenticate"));
		assertTrue(response.getContentType().startsWith("application/json"));
		String body = response.getContentAsString();
		assertTrue(body.contains("\"status\":401"));
		assertTrue(body.contains(Constants.UNAUTHORIZED_MESSAGE));
		assertTrue(body.contains("/api/admin/gateway/routes"));
	}

	@Test
	public void forbiddenRequestGets403Json() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("DELETE", "/api/admin/gateway/routes/1");
		MockHttpServletResponse response = new MockHttpServletResponse();

		new ApiAccessDeniedHandler(writer).handle(request, response, new AccessDeniedException("no"));

		assertEquals(403, response.getStatus());
		assertTrue(response.getContentAsString().contains(Constants.FORBIDDEN_MESSAGE));
	}

}
