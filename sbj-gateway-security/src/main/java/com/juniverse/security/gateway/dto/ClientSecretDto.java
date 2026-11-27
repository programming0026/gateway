package com.juniverse.security.gateway.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A new client secret (after a rotation).
 *
 * @param clientId     the client id
 * @param clientSecret the new secret (shown only once)
 * @author Java Universe
 */
@Schema(description = "The new secret of a client. This is the ONLY time it is returned: store it now")
public record ClientSecretDto(
		@Schema(description = "Client id", example = "billing-service") String clientId,
		@Schema(description = "The new client secret. The previous one stops working immediately",
				example = "R4nd0m-s3cr3t...") String clientSecret) {

	/**
	 * Hides the secret from logs.
	 *
	 * @return the text representation
	 */
	@Override
	public String toString() {
		return "ClientSecretDto[clientId=" + clientId + ", clientSecret=***]";
	}

}
