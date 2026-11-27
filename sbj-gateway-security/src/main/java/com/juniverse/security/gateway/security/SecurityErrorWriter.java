package com.juniverse.security.gateway.security;

import java.io.IOException;
import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import com.juniverse.security.gateway.dto.ErrorResponseDto;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.ObjectMapper;

/**
 * Writes the {@link ErrorResponseDto} of the failures detected by Spring Security, which happen
 * before the controllers (and so before the {@code GlobalExceptionHandler}).
 *
 * @author Java Universe
 */
@Component
@RequiredArgsConstructor
public class SecurityErrorWriter {

	/** The object mapper. */
	private final ObjectMapper objectMapper;

	/**
	 * Writes the error response.
	 *
	 * @param request  the request
	 * @param response the response
	 * @param status   the status
	 * @param message  the message
	 * @throws IOException if the response cannot be written
	 */
	public void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String message)
			throws IOException {
		response.setStatus(status.value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding("UTF-8");
		ErrorResponseDto body = new ErrorResponseDto(Instant.now(), status.value(), status.getReasonPhrase(), message,
				request.getRequestURI(), null);
		response.getWriter().write(objectMapper.writeValueAsString(body));
	}

}
