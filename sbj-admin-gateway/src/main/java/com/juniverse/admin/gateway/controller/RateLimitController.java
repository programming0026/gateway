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
import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.dto.RateLimitDto;
import com.juniverse.admin.gateway.dto.RateLimitRequestDto;
import com.juniverse.admin.gateway.service.RateLimitService;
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
 * REST endpoints to administer the rate limit of each route.
 *
 * @author Java Universe
 */
@RestController
@RequestMapping(Constants.RATE_LIMITS_PATH)
@RequiredArgsConstructor
@AdminApiResponses
@SecurityRequirement(name = Constants.BASIC_AUTH_SCHEME)
@Tag(name = "Rate limits",
		description = "Token bucket limit applied per client IP to each route. Routes without a limit use the "
				+ "gateway default. A change makes the gateway drop its cached rules, so it is applied right away")
public class RateLimitController {

	/** The rate limit service. */
	private final RateLimitService rateLimitService;

	/**
	 * Finds a page of rate limits.
	 *
	 * @param routeName the route to filter by
	 * @param page      the zero based page number
	 * @param size      the page size
	 * @return the page
	 */
	@GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "List rate limits", description = "Returns a page of rate limits ordered by id")
	@ApiResponse(responseCode = "200", description = "The page of rate limits")
	public PageDto<RateLimitDto> findAll(
			@Parameter(description = "Only the limits of this route") @RequestParam(required = false) String routeName,
			@Parameter(description = "Zero based page number") @RequestParam(defaultValue = Constants.DEFAULT_PAGE) @Min(0) int page,
			@Parameter(description = "Page size (1-100)") @RequestParam(defaultValue = Constants.DEFAULT_PAGE_SIZE) @Min(1) @Max(Constants.MAX_PAGE_SIZE) int size) {
		return rateLimitService.findAll(routeName, page, size);
	}

	/**
	 * Finds a rate limit.
	 *
	 * @param id the id
	 * @return the rate limit
	 */
	@GetMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get a rate limit", description = "Returns the rate limit with the given id")
	@ApiResponse(responseCode = "200", description = "The rate limit")
	@ApiResponse(responseCode = "404", description = "The rate limit does not exist")
	public RateLimitDto findById(@Parameter(description = "Rate limit id") @PathVariable Long id) {
		return rateLimitService.findById(id);
	}

	/**
	 * Creates a rate limit.
	 *
	 * @param request the data of the rate limit
	 * @return the created rate limit
	 */
	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Create a rate limit",
			description = "Creates the rate limit of a route. The route must exist and can only have one limit")
	@ApiResponse(responseCode = "201", description = "The rate limit was created")
	@ApiResponse(responseCode = "409", description = "The route already has a rate limit")
	public ResponseEntity<RateLimitDto> create(@Valid @RequestBody RateLimitRequestDto request) {
		RateLimitDto created = rateLimitService.create(request);
		return ResponseUtils.created(created, created.id());
	}

	/**
	 * Updates a rate limit.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated rate limit
	 */
	@PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Update a rate limit", description = "Replaces the data of a rate limit")
	@ApiResponse(responseCode = "200", description = "The rate limit was updated")
	@ApiResponse(responseCode = "404", description = "The rate limit does not exist")
	@ApiResponse(responseCode = "409", description = "The target route already has a rate limit")
	public RateLimitDto update(@Parameter(description = "Rate limit id") @PathVariable Long id,
			@Valid @RequestBody RateLimitRequestDto request) {
		return rateLimitService.update(id, request);
	}

	/**
	 * Deletes a rate limit.
	 *
	 * @param id the id
	 */
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Delete a rate limit",
			description = "Deletes a rate limit; the route falls back to the gateway default limit")
	@ApiResponse(responseCode = "204", description = "The rate limit was deleted")
	@ApiResponse(responseCode = "404", description = "The rate limit does not exist")
	public void delete(@Parameter(description = "Rate limit id") @PathVariable Long id) {
		rateLimitService.delete(id);
	}

}
