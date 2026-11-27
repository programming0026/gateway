package com.juniverse.security.gateway.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;

/**
 * Unit tests of the limit of failed sign in attempts: the counting, the lock, the filter and the listener.
 */
public class LoginLockoutTest {

	private static final Duration LOCK = Duration.ofMinutes(15);

	private Clock clock;

	private LoginAttemptService service;

	@BeforeEach
	public void setUp() {
		clock = mock(Clock.class);
		at("2026-01-01T10:00:00Z");
		service = new LoginAttemptService(3, LOCK, clock);
	}

	private void at(String instant) {
		when(clock.instant()).thenReturn(Instant.parse(instant));
	}

	@Test
	public void locksTheThirdFailedAttemptNotBefore() {
		service.recordFailure("maria");
		service.recordFailure("maria");
		assertTrue(service.lockRemaining("maria").isEmpty());

		service.recordFailure("maria");

		assertEquals(LOCK, service.lockRemaining("maria").orElseThrow());
	}

	@Test
	public void theLockEndsAfterItsTimeAndTheCountStartsAgain() {
		for (int i = 0; i < 3; i++) {
			service.recordFailure("maria");
		}
		at("2026-01-01T10:14:59Z");
		assertTrue(service.lockRemaining("maria").isPresent());

		at("2026-01-01T10:15:01Z");
		assertTrue(service.lockRemaining("maria").isEmpty());
		service.recordFailure("maria");
		service.recordFailure("maria");
		assertTrue(service.lockRemaining("maria").isEmpty());
	}

	@Test
	public void aSuccessfulSignInClearsTheCount() {
		service.recordFailure("maria");
		service.recordFailure("maria");

		service.reset("maria");
		service.recordFailure("maria");
		service.recordFailure("maria");

		assertTrue(service.lockRemaining("maria").isEmpty());
	}

	@Test
	public void oldFailuresAreForgotten() {
		service.recordFailure("maria");
		service.recordFailure("maria");

		at("2026-01-01T11:00:00Z");
		service.recordFailure("maria");

		assertTrue(service.lockRemaining("maria").isEmpty());
	}

	@Test
	public void theLockDoesNotDependOnTheCaseOrOnTheSpaces() {
		service.recordFailure("Maria");
		service.recordFailure(" MARIA ");
		service.recordFailure("maria");

		assertTrue(service.lockRemaining("mArIa ").isPresent());
		assertTrue(service.lockRemaining("ana").isEmpty());
	}

	private static MockHttpServletRequest basic(String username, String password) {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/admin/gateway/routes");
		String token = Base64.getEncoder().encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));
		request.addHeader("Authorization", "Basic " + token);
		return request;
	}

	private void lock(String username) {
		for (int i = 0; i < 3; i++) {
			service.recordFailure(username);
		}
	}

	@Test
	public void theFilterAnswers429ToALockedUserEvenWithTheRightPasswordAndSaysHowLong() throws Exception {
		SecurityErrorWriter writer = mock(SecurityErrorWriter.class);
		lock("maria");
		MockHttpServletResponse response = new MockHttpServletResponse();
		MockFilterChain chain = new MockFilterChain();

		new LoginLockoutFilter(service, writer).doFilter(basic("maria", "right: password"), response, chain);

		verify(writer).write(any(), eq(response), eq(HttpStatus.TOO_MANY_REQUESTS),
				eq("Too many failed attempts. Try again in 15 minute(s)"));
		assertEquals("901", response.getHeader("Retry-After"));
		assertEquals(null, chain.getRequest());
	}

	@Test
	public void theFilterLetsEverythingElsePass() throws Exception {
		SecurityErrorWriter writer = mock(SecurityErrorWriter.class);
		lock("maria");
		LoginLockoutFilter filter = new LoginLockoutFilter(service, writer);
		MockHttpServletRequest noHeader = new MockHttpServletRequest("GET", "/actuator/health");
		MockHttpServletRequest bearer = new MockHttpServletRequest("GET", "/x");
		bearer.addHeader("Authorization", "Bearer abc");
		MockHttpServletRequest garbage = new MockHttpServletRequest("GET", "/x");
		garbage.addHeader("Authorization", "Basic ***not-base64***");

		for (MockHttpServletRequest request : new MockHttpServletRequest[] { noHeader, bearer, garbage,
				basic("ana", "pw") }) {
			MockFilterChain chain = new MockFilterChain();
			filter.doFilter(request, new MockHttpServletResponse(), chain);
			assertFalse(chain.getRequest() == null);
		}
		verify(writer, never()).write(any(), any(), any(), any());
	}

	@Test
	public void theListenerCountsWrongPasswordsAndClearsOnSuccess() {
		LoginAttemptListener listener = new LoginAttemptListener(service);
		UsernamePasswordAuthenticationToken typed = UsernamePasswordAuthenticationToken.unauthenticated("Maria", "x");

		listener.onFailure(new AuthenticationFailureBadCredentialsEvent(typed, new BadCredentialsException("no")));
		listener.onFailure(new AuthenticationFailureBadCredentialsEvent(typed, new BadCredentialsException("no")));
		listener.onSuccess(new AuthenticationSuccessEvent(UsernamePasswordAuthenticationToken.authenticated("maria", "x",
				java.util.List.of())));
		listener.onFailure(new AuthenticationFailureBadCredentialsEvent(typed, new BadCredentialsException("no")));
		assertTrue(service.lockRemaining("maria").isEmpty());

		listener.onFailure(new AuthenticationFailureBadCredentialsEvent(typed, new BadCredentialsException("no")));
		listener.onFailure(new AuthenticationFailureBadCredentialsEvent(typed, new BadCredentialsException("no")));
		assertTrue(service.lockRemaining("maria").isPresent());
	}

}
