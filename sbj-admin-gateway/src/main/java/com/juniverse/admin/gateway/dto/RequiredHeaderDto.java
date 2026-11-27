package com.juniverse.admin.gateway.dto;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A required header.
 *
 * @param id                   the id
 * @param routeName            the route the rule applies to (null: every route)
 * @param headerName           the header name
 * @param valuePattern         regular expression the whole value must match
 * @param active               whether the rule is active
 * @param creationDatetime     when it was created (UTC)
 * @param modificationDatetime when it was last modified (UTC)
 * @author Java Universe
 */
@Schema(description = "A header that requests must carry")
public record RequiredHeaderDto(
		@Schema(description = "Required header id", example = "1") Long id,
		@Schema(description = "Route the rule applies to; null means every route", example = "project-a") String routeName,
		@Schema(description = "Header name", example = "X-Tenant-Id") String headerName,
		@Schema(description = "Regular expression the whole value must match; null means any non blank value",
				example = "[a-z0-9-]{3,20}") String valuePattern,
		@Schema(description = "Whether the rule is active", example = "true") boolean active,
		@Schema(description = "Creation date and time (UTC)") Instant creationDatetime,
		@Schema(description = "Last modification date and time (UTC)") Instant modificationDatetime) {

}
