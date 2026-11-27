package com.juniverse.security.gateway.dto;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * An API key of a client. Neither the key nor its hash is ever returned.
 *
 * @param id                   the id
 * @param routeName            the route the key is valid for
 * @param expirationDatetime   when the key expires (null: never)
 * @param active               whether the key is active
 * @param creationDatetime     when it was created (UTC)
 * @param modificationDatetime when it was last modified (UTC)
 * @author Java Universe
 */
@Schema(description = "An API key. Neither the key value nor its hash is ever returned")
public record ApiKeyDto(
		@Schema(description = "API key id", example = "12") Long id,
		@Schema(description = "Route the key is valid for", example = "payments-microservices") String routeName,
		@Schema(description = "Expiration instant (UTC); null means it does not expire") Instant expirationDatetime,
		@Schema(description = "Whether the key is active", example = "true") boolean active,
		@Schema(description = "Creation date and time (UTC)") Instant creationDatetime,
		@Schema(description = "Last modification date and time (UTC)") Instant modificationDatetime) {

}
