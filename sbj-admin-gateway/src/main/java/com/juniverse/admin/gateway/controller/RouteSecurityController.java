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
import com.juniverse.admin.gateway.dto.RouteSecurityDto;
import com.juniverse.admin.gateway.dto.RouteSecurityRequestDto;
import com.juniverse.admin.gateway.service.RouteSecurityService;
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
 * REST endpoints to administer the authentication required by each route.
 *
 * @author Java Universe
 */
@RestController
@RequestMapping(Constants.ROUTE_SECURITIES_PATH)
@RequiredArgsConstructor
@AdminApiResponses
@SecurityRequirement(name = Constants.BASIC_AUTH_SCHEME)
@Tag(name = "Route security",
		description = "Authentication required by each route (none, API key, JWT or either) and the key used to "
				+ "verify its JWTs. The JWT key is write only and is never returned. "
				+ "A change makes the gateway drop its cached rules, so it is applied right away")
public class RouteSecurityController {

	/** The route security service. */
	private final RouteSecurityService routeSecurityService;

	/**
	 * Finds a page of route security configurations.
	 *
	 * @param routeName the route to filter by
	 * @param page      the zero based page number
	 * @param size      the page size
	 * @return the page
	 */
	@GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "List route security configurations",
			description = "Returns a page of configurations ordered by id")
	@ApiResponse(responseCode = "200", description = "The page of configurations")
	public PageDto<RouteSecurityDto> findAll(
			@Parameter(description = "Only the configuration of this route") @RequestParam(required = false) String routeName,
			@Parameter(description = "Zero based page number") @RequestParam(defaultValue = Constants.DEFAULT_PAGE) @Min(0) int page,
			@Parameter(description = "Page size (1-100)") @RequestParam(defaultValue = Constants.DEFAULT_PAGE_SIZE) @Min(1) @Max(Constants.MAX_PAGE_SIZE) int size) {
		return routeSecurityService.findAll(routeName, page, size);
	}

	/**
	 * Finds a route security configuration.
	 *
	 * @param id the id
	 * @return the configuration
	 */
	@GetMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get a route security configuration",
			description = "Returns the configuration with the given id. The JWT key is not included")
	@ApiResponse(responseCode = "200", description = "The configuration")
	@ApiResponse(responseCode = "404", description = "The configuration does not exist")
	public RouteSecurityDto findById(@Parameter(description = "Route security id") @PathVariable Long id) {
		return routeSecurityService.findById(id);
	}

	/**
	 * Creates a route security configuration.
	 *
	 * @param request the data of the configuration
	 * @return the created configuration
	 */
	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Create a route security configuration",
			description = "Creates the authentication configuration of a route. The route must exist and can only have one. "
					+ "The JWT modes require an algorithm and a valid key")
	@ApiResponse(responseCode = "201", description = "The configuration was created")
	@ApiResponse(responseCode = "409", description = "The route already has a security configuration")
	public ResponseEntity<RouteSecurityDto> create(@Valid @RequestBody RouteSecurityRequestDto request) {
		RouteSecurityDto created = routeSecurityService.create(request);
		return ResponseUtils.created(created, created.id());
	}

	/**
	 * Updates a route security configuration.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated configuration
	 */
	@PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Update a route security configuration",
			description = "Replaces the configuration. The stored JWT key is kept when the request has none and "
					+ "the algorithm does not change; modes that do not use JWT clear the key")
	@ApiResponse(responseCode = "200", description = "The configuration was updated")
	@ApiResponse(responseCode = "404", description = "The configuration does not exist")
	@ApiResponse(responseCode = "409", description = "The target route already has a security configuration")
	public RouteSecurityDto update(@Parameter(description = "Route security id") @PathVariable Long id,
			@Valid @RequestBody RouteSecurityRequestDto request) {
		return routeSecurityService.update(id, request);
	}

	/**
	 * Deletes a route security configuration.
	 *
	 * @param id the id
	 */
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Delete a route security configuration",
			description = "Deletes the configuration; the route falls back to the gateway default authentication mode")
	@ApiResponse(responseCode = "204", description = "The configuration was deleted")
	@ApiResponse(responseCode = "404", description = "The configuration does not exist")
	public void delete(@Parameter(description = "Route security id") @PathVariable Long id) {
		routeSecurityService.delete(id);
	}

}
