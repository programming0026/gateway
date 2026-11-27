package com.juniverse.security.gateway.dto;

import java.util.Set;

import com.juniverse.security.gateway.util.Constants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Data to register an OAuth2 client.
 *
 * @param clientId              the client id (it cannot be changed later)
 * @param clientName            a descriptive name
 * @param routes                the routes the client may use
 * @param accessTokenTtlSeconds the lifetime of its access tokens
 * @param active                whether the client is active
 * @author Java Universe
 */
@Schema(description = "Data to register an OAuth2 client (client_credentials grant)")
public record ClientRequestDto(
		@Schema(description = "Client id used to request tokens. Letters, digits, dots, hyphens and underscores. "
				+ "It cannot be changed later", example = "billing-service")
		@NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{3,100}$",
				message = "must have 3 to 100 letters, digits, dots, hyphens or underscores") String clientId,
		@Schema(description = "Descriptive name", example = "Billing service")
		@NotBlank @Size(max = 150) String clientName,
		@Schema(description = "Names of the gateway routes the client may use. Its tokens only work on these routes "
				+ "and it can only create API keys for them", example = "[\"payments-microservices\"]")
		@NotEmpty Set<@NotBlank @Size(max = 100) String> routes,
		@Schema(description = "Lifetime of the access tokens, in seconds (60 to 86400). Defaults to 3600", example = "3600")
		@Min(Constants.MIN_TOKEN_TTL_SECONDS) @Max(Constants.MAX_TOKEN_TTL_SECONDS) Integer accessTokenTtlSeconds,
		@Schema(description = "Whether the client is active. Defaults to true", example = "true") Boolean active) {

}
