package com.juniverse.security.gateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.juniverse.security.gateway.documentation.SecurityApiResponses;
import com.juniverse.security.gateway.dto.ApiKeyDto;
import com.juniverse.security.gateway.dto.ClientCreatedDto;
import com.juniverse.security.gateway.dto.ClientDto;
import com.juniverse.security.gateway.dto.ClientRequestDto;
import com.juniverse.security.gateway.dto.ClientSecretDto;
import com.juniverse.security.gateway.dto.ClientUpdateDto;
import com.juniverse.security.gateway.dto.PageDto;
import com.juniverse.security.gateway.service.ClientService;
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
 * REST endpoints (administrator) to manage the OAuth2 clients that ask for tokens.
 *
 * @author Java Universe
 */
@RestController
@RequestMapping(Constants.CLIENTS_PATH)
@RequiredArgsConstructor
@SecurityApiResponses
@SecurityRequirement(name = Constants.BASIC_AUTH_SCHEME)
@Tag(name = "OAuth2 clients",
		description = "Applications that obtain access tokens (client_credentials grant) for the gateway routes they are "
				+ "allowed to use. Administrator only (HTTP Basic). Tokens are requested at POST /oauth2/token")
public class ClientController {

	/** The client service. */
	private final ClientService clientService;

	/**
	 * Finds a page of clients.
	 *
	 * @param page the zero based page number
	 * @param size the page size
	 * @return the page
	 */
	@GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "List clients", description = "Returns a page of clients ordered by id. The secrets are never returned")
	@ApiResponse(responseCode = "200", description = "The page of clients")
	public PageDto<ClientDto> findAll(
			@Parameter(description = "Zero based page number") @RequestParam(defaultValue = Constants.DEFAULT_PAGE) @Min(0) int page,
			@Parameter(description = "Page size (1-100)") @RequestParam(defaultValue = Constants.DEFAULT_PAGE_SIZE) @Min(1) @Max(Constants.MAX_PAGE_SIZE) int size) {
		return clientService.findAll(page, size);
	}

	/**
	 * Finds a client.
	 *
	 * @param clientId the client id
	 * @return the client
	 */
	@GetMapping(path = "/{clientId}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get a client", description = "Returns the client with the given client id")
	@ApiResponse(responseCode = "200", description = "The client")
	@ApiResponse(responseCode = "404", description = "The client does not exist")
	public ClientDto findByClientId(@Parameter(description = "Client id") @PathVariable String clientId) {
		return clientService.findByClientId(clientId);
	}

	/**
	 * Registers a client.
	 *
	 * @param request the data of the client
	 * @return the client and its secret
	 */
	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Register a client",
			description = "Registers a client for existing gateway routes and generates its secret. "
					+ "The response is the ONLY time the secret is returned: store it, it cannot be retrieved again")
	@ApiResponse(responseCode = "201", description = "The client was registered")
	@ApiResponse(responseCode = "409", description = "A client with that id already exists")
	public ResponseEntity<ClientCreatedDto> create(@Valid @RequestBody ClientRequestDto request) {
		ClientCreatedDto created = clientService.create(request);
		return ResponseUtils.created(created, created.client().clientId());
	}

	/**
	 * Updates a client.
	 *
	 * @param clientId the client id
	 * @param request  the new data
	 * @return the updated client
	 */
	@PutMapping(path = "/{clientId}", consumes = MediaType.APPLICATION_JSON_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Update a client",
			description = "Replaces the name, routes, token lifetime and state of a client. Deactivating a client, or "
					+ "removing a route from it, deactivates the API keys that depend on it. Tokens already issued stay "
					+ "valid until they expire, but they can no longer create API keys")
	@ApiResponse(responseCode = "200", description = "The client was updated")
	@ApiResponse(responseCode = "404", description = "The client does not exist")
	public ClientDto update(@Parameter(description = "Client id") @PathVariable String clientId,
			@Valid @RequestBody ClientUpdateDto request) {
		return clientService.update(clientId, request);
	}

	/**
	 * Generates a new secret for a client.
	 *
	 * @param clientId the client id
	 * @return the new secret
	 */
	@PostMapping(path = "/{clientId}/rotate-secret", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Rotate the secret of a client",
			description = "Generates a new secret. The previous one stops working immediately. "
					+ "The response is the ONLY time the new secret is returned")
	@ApiResponse(responseCode = "200", description = "The secret was rotated")
	@ApiResponse(responseCode = "404", description = "The client does not exist")
	public ClientSecretDto rotateSecret(@Parameter(description = "Client id") @PathVariable String clientId) {
		return clientService.rotateSecret(clientId);
	}

	/**
	 * Deletes a client.
	 *
	 * @param clientId the client id
	 */
	@DeleteMapping("/{clientId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Delete a client", description = "Deletes a client and all the API keys it generated")
	@ApiResponse(responseCode = "204", description = "The client was deleted")
	@ApiResponse(responseCode = "404", description = "The client does not exist")
	public void delete(@Parameter(description = "Client id") @PathVariable String clientId) {
		clientService.delete(clientId);
	}

	/**
	 * Finds a page of the API keys generated by a client.
	 *
	 * @param clientId the client id
	 * @param page     the zero based page number
	 * @param size     the page size
	 * @return the page
	 */
	@GetMapping(path = "/{clientId}/api-keys", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "List the API keys of a client",
			description = "Returns a page of the API keys the client generated, without their values")
	@ApiResponse(responseCode = "200", description = "The page of API keys")
	@ApiResponse(responseCode = "404", description = "The client does not exist")
	public PageDto<ApiKeyDto> findApiKeys(@Parameter(description = "Client id") @PathVariable String clientId,
			@Parameter(description = "Zero based page number") @RequestParam(defaultValue = Constants.DEFAULT_PAGE) @Min(0) int page,
			@Parameter(description = "Page size (1-100)") @RequestParam(defaultValue = Constants.DEFAULT_PAGE_SIZE) @Min(1) @Max(Constants.MAX_PAGE_SIZE) int size) {
		return clientService.findApiKeys(clientId, page, size);
	}

	/**
	 * Revokes an API key generated by a client.
	 *
	 * @param clientId the client id
	 * @param id       the id of the key
	 */
	@DeleteMapping("/{clientId}/api-keys/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Revoke an API key of a client",
			description = "Deletes one of the API keys the client generated; it stops working on the gateway immediately")
	@ApiResponse(responseCode = "204", description = "The API key was revoked")
	@ApiResponse(responseCode = "404", description = "The client does not exist or did not generate that key")
	public void revokeApiKey(@Parameter(description = "Client id") @PathVariable String clientId,
			@Parameter(description = "API key id") @PathVariable Long id) {
		clientService.revokeApiKey(clientId, id);
	}

}
