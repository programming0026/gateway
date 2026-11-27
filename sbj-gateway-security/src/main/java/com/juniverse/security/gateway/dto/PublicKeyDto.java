package com.juniverse.security.gateway.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The public key that verifies the access tokens.
 *
 * @param keyId        the key id ({@code kid} header of the tokens)
 * @param algorithm    the signature algorithm
 * @param publicKeyPem the PEM encoded public key (X.509)
 * @author Java Universe
 */
@Schema(description = "Public key that verifies the access tokens issued by this server")
public record PublicKeyDto(
		@Schema(description = "Key id (the kid header of the tokens)", example = "sbj-gateway-security-1") String keyId,
		@Schema(description = "Signature algorithm", example = "RS256") String algorithm,
		@Schema(description = "PEM encoded public key. Store it as the JWT key (RS256) of the routes whose tokens come from this server")
		String publicKeyPem) {

}
