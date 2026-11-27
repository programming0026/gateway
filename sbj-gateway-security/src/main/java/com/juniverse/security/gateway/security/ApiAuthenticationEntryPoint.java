package com.juniverse.security.gateway.security;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import com.juniverse.security.gateway.util.Constants;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/**
 * Answers {@code 401} with a JSON body when the credentials are missing or wrong. It deliberately
 * does NOT send the {@code WWW-Authenticate: Basic} challenge: it would make browsers open their
 * own login dialog over the web application instead of letting it show its own error. Clients
 * that use HTTP Basic (curl, Swagger UI, the web application) send the credentials up front.
 *
 * @author Java Universe
 */
@Component
@RequiredArgsConstructor
public class ApiAuthenticationEntryPoint implements AuthenticationEntryPoint {

	/** The error writer. */
	private final SecurityErrorWriter errorWriter;

	/**
	 * Starts the authentication failure response.
	 *
	 * @param request       the request
	 * @param response      the response
	 * @param authException the exception
	 * @throws IOException if the response cannot be written
	 */
	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException authException) throws IOException {
		errorWriter.write(request, response, HttpStatus.UNAUTHORIZED, Constants.UNAUTHORIZED_MESSAGE);
	}

}
