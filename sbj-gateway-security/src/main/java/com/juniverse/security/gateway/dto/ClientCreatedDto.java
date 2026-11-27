package com.juniverse.security.gateway.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A newly registered client. It is the only response (with the secret rotation) that contains the secret.
 *
 * @param client       the client
 * @param clientSecret the client secret (shown only once)
 * @author Java Universe
 */
@Schema(description = "A newly registered client. This is the ONLY time its secret is returned: store it now")
public record ClientCreatedDto(
		@Schema(description = "The registered client") ClientDto client,
		@Schema(description = "The client secret. Send it with the client id to /oauth2/token. It cannot be retrieved again",
				example = "R4nd0m-s3cr3t...") String clientSecret) {

	/**
	 * Hides the secret from logs.
	 *
	 * @return the text representation
	 */
	@Override
	public String toString() {
		return "ClientCreatedDto[client=" + client + ", clientSecret=***]";
	}

}
