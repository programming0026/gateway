package com.juniverse.security.gateway.util;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Response helpers shared by the controllers.
 *
 * @author Java Universe
 */
public final class ResponseUtils {

	/**
	 * Instantiates a new response utils. Not intended to be instantiated.
	 */
	private ResponseUtils() {
		throw new UnsupportedOperationException("Utility class");
	}

	/**
	 * Builds a 201 response with the {@code Location} header of the new resource
	 * (the current request URI followed by the id).
	 *
	 * @param body the created resource
	 * @param id   the id of the created resource
	 * @param <T>  the body type
	 * @return the response
	 */
	public static <T> ResponseEntity<T> created(T body, Object id) {
		URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(id).toUri();
		return ResponseEntity.created(location).body(body);
	}

}
