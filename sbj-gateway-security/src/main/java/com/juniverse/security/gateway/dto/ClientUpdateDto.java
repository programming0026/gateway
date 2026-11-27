package com.juniverse.security.gateway.dto;

import java.util.Set;

import com.juniverse.security.gateway.util.Constants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/**
 * Data to update an OAuth2 client. The client id and the secret are not changed here.
 *
 * @param clientName            a descriptive name
 * @param routes                the routes the client may use
 * @param accessTokenTtlSeconds the lifetime of its access tokens
 * @param active                whether the client is active
 * @author Java Universe
 */
@Schema(description = "Data to update an OAuth2 client. The id and the secret are not changed here")
public record ClientUpdateDto(
		@Schema(description = "Descriptive name", example = "Billing service") @NotBlank @Size(max = 150) String clientName,
		@Schema(description = "Names of the gateway routes the client may use. The API keys of the routes that are "
				+ "removed are deactivated", example = "[\"payments-microservices\"]")
		@NotEmpty Set<@NotBlank @Size(max = 100) String> routes,
		@Schema(description = "Lifetime of the access tokens, in seconds (60 to 86400). Keeps the current value when omitted",
				example = "3600")
		@Min(Constants.MIN_TOKEN_TTL_SECONDS) @Max(Constants.MAX_TOKEN_TTL_SECONDS) Integer accessTokenTtlSeconds,
		@Schema(description = "Whether the client is active. Deactivating it also deactivates its API keys. "
				+ "Keeps the current value when omitted", example = "true") Boolean active) {

}
