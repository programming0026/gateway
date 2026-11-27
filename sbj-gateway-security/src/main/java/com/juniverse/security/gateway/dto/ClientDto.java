package com.juniverse.security.gateway.dto;

import java.time.Instant;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * An OAuth2 client. The secret is never returned.
 *
 * @param clientId              the client id
 * @param clientName            the descriptive name
 * @param routes                the routes the client may use
 * @param accessTokenTtlSeconds the lifetime of its access tokens
 * @param active                whether the client is active
 * @param creationDatetime      when it was created (UTC)
 * @param modificationDatetime  when it was last modified (UTC)
 * @author Java Universe
 */
@Schema(description = "An OAuth2 client. The secret is never returned")
public record ClientDto(
		@Schema(description = "Client id", example = "billing-service") String clientId,
		@Schema(description = "Descriptive name", example = "Billing service") String clientName,
		@Schema(description = "Routes the client may use", example = "[\"payments-microservices\"]") List<String> routes,
		@Schema(description = "Lifetime of the access tokens, in seconds", example = "3600") int accessTokenTtlSeconds,
		@Schema(description = "Whether the client is active", example = "true") boolean active,
		@Schema(description = "Creation date and time (UTC)") Instant creationDatetime,
		@Schema(description = "Last modification date and time (UTC)") Instant modificationDatetime) {

}
