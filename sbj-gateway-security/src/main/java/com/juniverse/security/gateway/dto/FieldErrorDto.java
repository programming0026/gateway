package com.juniverse.security.gateway.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Validation error of one field of the request.
 *
 * @param field   the field name
 * @param message the validation message
 * @author Java Universe
 */
@Schema(description = "Validation error of one request field")
public record FieldErrorDto(
		@Schema(description = "Name of the invalid field", example = "name") String field,
		@Schema(description = "Why the value is not valid", example = "must not be blank") String message) {

}
