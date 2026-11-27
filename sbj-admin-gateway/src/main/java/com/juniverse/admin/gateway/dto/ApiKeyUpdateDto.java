package com.juniverse.admin.gateway.dto;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Data to update an API key. The route and the key value cannot be changed.
 *
 * @param expirationDatetime when the key expires (null: never)
 * @param active             whether the key is active
 * @author Java Universe
 */
@Schema(description = "Data to update an API key. The route and the key value cannot be changed")
public record ApiKeyUpdateDto(
		@Schema(description = "Expiration instant in ISO-8601 (UTC). Null removes the expiration. "
				+ "A past instant makes the key invalid", example = "2027-01-01T00:00:00Z")
		Instant expirationDatetime,
		@Schema(description = "Whether the key is active. Keeps the current value when omitted", example = "false")
		Boolean active) {

}
