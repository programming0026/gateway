package com.juniverse.security.gateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.juniverse.security.gateway.documentation.SecurityApiResponses;
import com.juniverse.security.gateway.dto.ApiKeyCreatedDto;
import com.juniverse.security.gateway.dto.ApiKeyDto;
import com.juniverse.security.gateway.dto.ApiKeyRequestDto;
import com.juniverse.security.gateway.dto.PageDto;
import com.juniverse.security.gateway.service.ClientApiKeyService;
import com.juniverse.security.gateway.util.Constants;
import com.juniverse.security.gateway.util.ResponseUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;

/**
 * REST endpoints for an OAuth2 client to manage its own API keys. The client is the subject of the
 * access token it sends in the Authorization header.
 *
 * @author Java Universe
 */
@RestController
@RequestMapping(Constants.API_KEYS_PATH)
@RequiredArgsConstructor
@SecurityApiResponses
@SecurityRequirement(name = Constants.BEARER_AUTH_SCHEME)
@Tag(name = "API keys",
		description = "API keys that a client generates for its own routes. Authenticated with the access token issued "
				+ "by POST /oauth2/token (Authorization: Bearer). Only the hash of a key is stored: the value is "
				+ "returned once, when it is generated. Clients send the key to the gateway in the X-API-Key header")
public class ApiKeyController {

	/** The client API key service. */
	private final ClientApiKeyService apiKeyService;

	/**
	 * Generates an API key.
	 *
	 * @param jwt     the access token of the client
	 * @param request the data of the key
	 * @return the key, including its value
	 */
	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Generate an API key",
			description = "Generates an API key for one of the routes of the client. The response is the ONLY time "
					+ "the key value is returned: store it, it cannot be retrieved again")
	@ApiResponse(responseCode = "201", description = "The API key was generated")
	@ApiResponse(responseCode = "403", description = "The client is not allowed to use that route or is not active")
	@ApiResponse(responseCode = "409", description = "The client reached its limit of API keys")
	public ResponseEntity<ApiKeyCreatedDto> create(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody ApiKeyRequestDto request) {
		ApiKeyCreatedDto created = apiKeyService.create(jwt.getSubject(), request);
		return ResponseUtils.created(created, created.key().id());
	}

	/**
	 * Finds a page of the API keys of the client.
	 *
	 * @param jwt  the access token of the client
	 * @param page the zero based page number
	 * @param size the page size
	 * @return the page
	 */
	@GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "List my API keys", description = "Returns a page of the API keys of the client, without their values")
	@ApiResponse(responseCode = "200", description = "The page of API keys")
	public PageDto<ApiKeyDto> findAll(@AuthenticationPrincipal Jwt jwt,
			@Parameter(description = "Zero based page number") @RequestParam(defaultValue = Constants.DEFAULT_PAGE) @Min(0) int page,
			@Parameter(description = "Page size (1-100)") @RequestParam(defaultValue = Constants.DEFAULT_PAGE_SIZE) @Min(1) @Max(Constants.MAX_PAGE_SIZE) int size) {
		return apiKeyService.findAll(jwt.getSubject(), page, size);
	}

	/**
	 * Revokes an API key.
	 *
	 * @param jwt the access token of the client
	 * @param id  the id of the key
	 */
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Revoke an API key", description = "Deletes one of the API keys of the client; it stops working on the gateway immediately")
	@ApiResponse(responseCode = "204", description = "The API key was revoked")
	@ApiResponse(responseCode = "404", description = "The client has no API key with that id")
	public void delete(@AuthenticationPrincipal Jwt jwt, @Parameter(description = "API key id") @PathVariable Long id) {
		apiKeyService.delete(jwt.getSubject(), id);
	}

}
