package com.juniverse.admin.gateway.dto;

import com.juniverse.admin.gateway.validation.ValidRegex;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Data to create or update a required header.
 *
 * @param routeName    the route the rule applies to (null: every route)
 * @param headerName   the header name
 * @param valuePattern regular expression the whole value must match (optional)
 * @param active       whether the rule is active
 * @author Java Universe
 */
@Schema(description = "Data to create or update a required header")
public record RequiredHeaderRequestDto(
		@Schema(description = "Route the rule applies to. Empty or null means every route", example = "project-a")
		@Size(max = 100) String routeName,
		@Schema(description = "Header name (case insensitive)", example = "X-Tenant-Id")
		@NotBlank @Size(max = 100) @Pattern(regexp = "^[A-Za-z0-9-]+$",
				message = "must contain only letters, digits and hyphens") String headerName,
		@Schema(description = "Optional regular expression the whole header value must match. "
				+ "Without it any non blank value is accepted", example = "[a-z0-9-]{3,20}")
		@Size(max = 255) @ValidRegex String valuePattern,
		@Schema(description = "Whether the rule is active. Defaults to true on create and keeps the current value on update",
				example = "true")
		Boolean active) {

}
