package com.juniverse.security.gateway.exception;

import java.io.Serial;

import org.springframework.http.HttpStatus;

import com.juniverse.security.gateway.util.Constants;

/**
 * Business exception carrying a message and the HTTP status code that must be
 * returned to the client.
 *
 * @author Java Universe
 */
public class ServicioException extends RuntimeException {

	@Serial
	private static final long serialVersionUID = 1L;

	/** The HTTP status to return to the client. */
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
	 * Builds a 404 exception for a missing resource.
	 *
	 * @param label the kind of resource
	 * @param id    the id that was not found
	 * @return the exception
	 */
	public static ServicioException notFound(String label, Long id) {
		return new ServicioException(String.format(Constants.NOT_FOUND_FORMAT, label, id), HttpStatus.NOT_FOUND);
	}

	/**
	 * Builds a 404 exception for a missing resource identified by a name.
	 *
	 * @param label the kind of resource
	 * @param name  the name that was not found
	 * @return the exception
	 */
	public static ServicioException notFound(String label, String name) {
		return new ServicioException(String.format(Constants.NOT_FOUND_NAME_FORMAT, label, name),
				HttpStatus.NOT_FOUND);
	}

	/**
	 * Builds a 403 exception.
	 *
	 * @param message the message
	 * @return the exception
	 */
	public static ServicioException forbidden(String message) {
		return new ServicioException(message, HttpStatus.FORBIDDEN);
	}

	/**
	 * Builds a 400 exception.
	 *
	 * @param message the message
	 * @return the exception
	 */
	public static ServicioException badRequest(String message) {
		return new ServicioException(message, HttpStatus.BAD_REQUEST);
	}

	/**
	 * Builds a 409 exception.
	 *
	 * @param message the message
	 * @return the exception
	 */
	public static ServicioException conflict(String message) {
		return new ServicioException(message, HttpStatus.CONFLICT);
	}

	/**
	 * Gets the HTTP status.
	 *
	 * @return the status
	 */
	public HttpStatus getStatus() {
		return status;
	}

}
