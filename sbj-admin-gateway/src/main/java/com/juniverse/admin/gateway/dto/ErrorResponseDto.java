package com.juniverse.admin.gateway.dto;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Error body returned to the client when a request fails.
 *
 * @param timestamp the moment the error happened
 * @param status    the HTTP status code
 * @param error     the HTTP status reason phrase
 * @param message   the error message
 * @param path      the requested path
 * @param errors    the field errors (only for validation failures)
 * @author Java Universe
 */
@Schema(description = "Error returned when a request fails")
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ErrorResponseDto(
		@Schema(description = "Moment the error happened (UTC)") Instant timestamp,
		@Schema(description = "HTTP status code", example = "400") int status,
		@Schema(description = "HTTP status reason phrase", example = "Bad Request") String error,
		@Schema(description = "What went wrong", example = "The request is not valid") String message,
		@Schema(description = "Requested path", example = "/api/admin/gateway/routes") String path,
		@Schema(description = "Invalid fields (only for validation failures)") List<FieldErrorDto> errors) {

}
