package com.juniverse.security.gateway.controller;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.juniverse.security.gateway.dto.PublicKeyDto;
import com.juniverse.security.gateway.security.SigningKeyService;
import com.juniverse.security.gateway.util.Constants;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Publishes the public key that verifies the access tokens. It is public: a public key is not secret.
 *
 * @author Java Universe
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Public key",
		description = "Public key that verifies the access tokens. Store it as the JWT key (RS256) of every gateway "
				+ "route whose tokens are issued by this server. The standard JWK Set is at GET /oauth2/jwks")
public class PublicKeyController {

	/** The signing key service. */
	private final SigningKeyService signingKeyService;

	/**
	 * Gets the public key with its metadata.
	 *
	 * @return the public key
	 */
	@GetMapping(path = Constants.PUBLIC_KEY_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get the public key", description = "Returns the key id, the algorithm and the PEM encoded public key")
	@ApiResponse(responseCode = "200", description = "The public key")
	public PublicKeyDto publicKey() {
		return new PublicKeyDto(signingKeyService.keyId(), Constants.SIGNING_ALGORITHM, signingKeyService.publicKeyPem());
	}

	/**
	 * Gets only the PEM text of the public key.
	 *
	 * @return the PEM text
	 */
	@GetMapping(path = Constants.PUBLIC_KEY_PATH + ".pem", produces = MediaType.TEXT_PLAIN_VALUE)
	@Operation(summary = "Get the public key as PEM",
			description = "Returns just the PEM text, ready to be pasted as the JWT key of a route")
	@ApiResponse(responseCode = "200", description = "The PEM encoded public key")
	public String publicKeyPem() {
		return signingKeyService.publicKeyPem();
	}

}
