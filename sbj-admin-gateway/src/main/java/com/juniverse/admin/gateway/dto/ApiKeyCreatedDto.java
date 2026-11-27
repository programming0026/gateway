package com.juniverse.admin.gateway.dto;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A newly created API key. It is the only response that contains the key value.
 *
 * @param id                   the id
 * @param routeName            the route the key is valid for
 * @param apiKey               the key value (shown only once)
 * @param expirationDatetime   when the key expires (null: never)
 * @param active               whether the key is active
 * @param creationDatetime     when it was created (UTC)
 * @author Java Universe
 */
@Schema(description = "A newly created API key. This is the ONLY time the key value is returned: store it now")
public record ApiKeyCreatedDto(
		@Schema(description = "API key id", example = "1") Long id,
		@Schema(description = "Route the key is valid for", example = "project-a") String routeName,
		@Schema(description = "The key value. Clients send it in the X-API-Key header. It cannot be retrieved again",
				example = "sbj_Zm9vYmFyYmF6cXV4...") String apiKey,
		@Schema(description = "Expiration instant (UTC); null means it does not expire") Instant expirationDatetime,
		@Schema(description = "Whether the key is active", example = "true") boolean active,
		@Schema(description = "Creation date and time (UTC)") Instant creationDatetime) {

	/**
	 * Hides the key from logs.
	 *
	 * @return the text representation
	 */
	@Override
	public String toString() {
		return "ApiKeyCreatedDto[id=" + id + ", routeName=" + routeName + ", apiKey=***, expirationDatetime="
				+ expirationDatetime + ", active=" + active + "]";
	}

}
