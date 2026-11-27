package com.juniverse.security.gateway.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import com.juniverse.security.gateway.util.Constants;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/**
 * Answers 429 to the requests that sign in (HTTP Basic) with a locked user name, before the password is
 * even checked: a locked user cannot get in with the right password until the lock ends.
 *
 * @author Java Universe
 */
@RequiredArgsConstructor
public class LoginLockoutFilter extends OncePerRequestFilter {

	/** The prefix of the Basic authorization header. */
	private static final String BASIC_PREFIX = "Basic ";

	/** The failed attempts. */
	private final LoginAttemptService loginAttemptService;

	/** Writes the error body. */
	private final SecurityErrorWriter errorWriter;

	/**
	 * Rejects the request when its user name is locked.
	 *
	 * @param request  the request
	 * @param response the response
	 * @param chain    the rest of the chain
	 * @throws ServletException if the chain fails
	 * @throws IOException      if the response cannot be written
	 */
	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Optional<Duration> left = basicUsername(request).flatMap(loginAttemptService::lockRemaining);
		if (left.isPresent()) {
			response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(left.get().toSeconds() + 1));
			errorWriter.write(request, response, HttpStatus.TOO_MANY_REQUESTS,
					String.format(Constants.LOCKED_MESSAGE_FORMAT, minutes(left.get())));
			return;
		}
		chain.doFilter(request, response);
	}

	/**
	 * The user name of an HTTP Basic request.
	 *
	 * @param request the request
	 * @return the user name, or empty when the request does not use Basic or it is malformed
	 */
	private static Optional<String> basicUsername(HttpServletRequest request) {
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (header == null || !header.regionMatches(true, 0, BASIC_PREFIX, 0, BASIC_PREFIX.length())) {
			return Optional.empty();
		}
		try {
			String decoded = new String(Base64.getDecoder().decode(header.substring(BASIC_PREFIX.length()).trim()),
					StandardCharsets.UTF_8);
			int colon = decoded.indexOf(':');
			return colon < 0 ? Optional.empty() : Optional.of(decoded.substring(0, colon));
		} catch (IllegalArgumentException e) {
			return Optional.empty();
		}
	}

	/**
	 * Rounds a time up to whole minutes, for the message.
	 *
	 * @param duration the time
	 * @return the minutes, at least 1
	 */
	static long minutes(Duration duration) {
		return Math.max(1, (duration.toSeconds() + 59) / 60);
	}

}
