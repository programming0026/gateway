package com.juniverse.admin.gateway.controller;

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

import com.juniverse.admin.gateway.documentation.AdminApiResponses;
import com.juniverse.admin.gateway.dto.ApiKeyCreatedDto;
import com.juniverse.admin.gateway.dto.ApiKeyDto;
import com.juniverse.admin.gateway.dto.ApiKeyRequestDto;
import com.juniverse.admin.gateway.dto.ApiKeyUpdateDto;
import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.service.ApiKeyService;
import com.juniverse.admin.gateway.util.Constants;
import com.juniverse.admin.gateway.util.ResponseUtils;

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
 * REST endpoints to administer the API keys.
 *
 * @author Java Universe
 */
@RestController
@RequestMapping(Constants.API_KEYS_PATH)
@RequiredArgsConstructor
@AdminApiResponses
@SecurityRequirement(name = Constants.BASIC_AUTH_SCHEME)
@Tag(name = "API keys",
		description = "API keys that clients send in the X-API-Key header. Each key is valid for one route only. "
				+ "Only the SHA-256 hash is stored, so the key value is returned a single time, when it is created. "
				+ "The gateway checks the keys on every request: changes apply immediately")
public class ApiKeyController {

	/** The API key service. */
	private final ApiKeyService apiKeyService;

	/**
	 * Finds a page of API keys.
	 *
	 * @param routeName the route to filter by
	 * @param page      the zero based page number
	 * @param size      the page size
	 * @return the page
	 */
	@GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "List API keys",
			description = "Returns a page of API keys ordered by id. The key values are never returned")
	@ApiResponse(responseCode = "200", description = "The page of API keys")
	public PageDto<ApiKeyDto> findAll(
			@Parameter(description = "Only the keys of this route") @RequestParam(required = false) String routeName,
			@Parameter(description = "Zero based page number") @RequestParam(defaultValue = Constants.DEFAULT_PAGE) @Min(0) int page,
			@Parameter(description = "Page size (1-100)") @RequestParam(defaultValue = Constants.DEFAULT_PAGE_SIZE) @Min(1) @Max(Constants.MAX_PAGE_SIZE) int size) {
		return apiKeyService.findAll(routeName, page, size);
	}

	/**
	 * Finds an API key.
	 *
	 * @param id the id
	 * @return the API key
	 */
	@GetMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get an API key", description = "Returns the API key with the given id, without its value")
	@ApiResponse(responseCode = "200", description = "The API key")
	@ApiResponse(responseCode = "404", description = "The API key does not exist")
	public ApiKeyDto findById(@Parameter(description = "API key id") @PathVariable Long id) {
		return apiKeyService.findById(id);
	}

	/**
	 * Generates an API key.
	 *
	 * @param request the data of the key
	 * @return the created key, including its value
	 */
	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Generate an API key",
			description = "Generates a random API key for an existing route. The response is the ONLY time the key "
					+ "value is returned: store it, it cannot be retrieved again")
	@ApiResponse(responseCode = "201", description = "The API key was generated")
	public ResponseEntity<ApiKeyCreatedDto> create(@Valid @RequestBody ApiKeyRequestDto request) {
		ApiKeyCreatedDto created = apiKeyService.create(request);
		return ResponseUtils.created(created, created.id());
	}

	/**
	 * Updates an API key.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated key
	 */
	@PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Update an API key",
			description = "Changes the expiration or the active flag. The route and the key value cannot be changed")
	@ApiResponse(responseCode = "200", description = "The API key was updated")
	@ApiResponse(responseCode = "404", description = "The API key does not exist")
	public ApiKeyDto update(@Parameter(description = "API key id") @PathVariable Long id,
			@Valid @RequestBody ApiKeyUpdateDto request) {
		return apiKeyService.update(id, request);
	}

	/**
	 * Deletes an API key.
	 *
	 * @param id the id
	 */
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Delete an API key", description = "Revokes the API key permanently")
	@ApiResponse(responseCode = "204", description = "The API key was deleted")
	@ApiResponse(responseCode = "404", description = "The API key does not exist")
	public void delete(@Parameter(description = "API key id") @PathVariable Long id) {
		apiKeyService.delete(id);
	}

}
