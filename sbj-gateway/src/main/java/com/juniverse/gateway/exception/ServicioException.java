package com.juniverse.gateway.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.io.Serial;

/**
 * Business exception carrying a message and the HTTP status code that must be
 * returned to the client.
 *
 * @author Java Universe
 */
@Getter
public class ServicioException extends RuntimeException {

	@Serial
	private static final long serialVersionUID = 1L;

	/** The HTTP status to return to the client.
	 * -- GETTER --
	 *  Gets the HTTP status.
	 *
	 * @return the status
	 */
	private final HttpStatus status;

	/**
	 * Instantiates a new servicio exception.
	 *
	 * @param message the message
	 * @param status  the HTTP status
	 */
	public ServicioException(String message, HttpStatus status) {
		super(message);
		this.status = status;
	}

	/**
	 * Instantiates a new servicio exception with a cause.
	 *
	 * @param message the message
	 * @param status  the HTTP status
	 * @param cause   the cause
	 */
	public ServicioException(String message, HttpStatus status, Throwable cause) {
		super(message, cause);
		this.status = status;
	}

}
