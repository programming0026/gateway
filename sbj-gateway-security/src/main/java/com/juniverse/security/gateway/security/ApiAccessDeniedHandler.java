package com.juniverse.security.gateway.security;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import com.juniverse.security.gateway.util.Constants;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/**
 * Answers {@code 403} with a JSON body when an authenticated user is not allowed to do something.
 *
 * @author Java Universe
 */
@Component
@RequiredArgsConstructor
public class ApiAccessDeniedHandler implements AccessDeniedHandler {

	/** The error writer. */
	private final SecurityErrorWriter errorWriter;

	/**
	 * Handles the access denied failure.
	 *
	 * @param request               the request
	 * @param response              the response
	 * @param accessDeniedException the exception
	 * @throws IOException if the response cannot be written
	 */
	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response,
			AccessDeniedException accessDeniedException) throws IOException {
		errorWriter.write(request, response, HttpStatus.FORBIDDEN, Constants.FORBIDDEN_MESSAGE);
	}

}
