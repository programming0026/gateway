package com.juniverse.gateway.dto;

import java.time.Instant;

/**
 * Error body returned to the client when a request fails.
 *
 * @param timestamp the moment the error happened
 * @param status    the HTTP status code
 * @param error     the HTTP status reason phrase
 * @param message   the error message
 * @param path      the requested path
 * @author Java Universe
 */
public record ErrorResponseDto(Instant timestamp, int status, String error, String message, String path) {

}
