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
import com.juniverse.admin.gateway.dto.RouteDto;
import com.juniverse.admin.gateway.dto.RouteRequestDto;
import com.juniverse.admin.gateway.service.RouteService;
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
 * REST endpoints to administer the routes of the gateway.
 *
 * @author Java Universe
 */
@RestController
@RequestMapping(Constants.ROUTES_PATH)
@RequiredArgsConstructor
@AdminApiResponses
@SecurityRequirement(name = Constants.BASIC_AUTH_SCHEME)
@Tag(name = "Routes", description = "Routes served by the gateway. Every change asks the gateway to reload its routes")
public class RouteController {

	/** The route service. */
	private final RouteService routeService;

	/**
	 * Finds a page of routes.
	 *
	 * @param page the zero based page number
	 * @param size the page size
	 * @return the page
	 */
	@GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "List routes", description = "Returns a page of routes ordered by id")
	@ApiResponse(responseCode = "200", description = "The page of routes")
	public PageDto<RouteDto> findAll(
			@Parameter(description = "Zero based page number") @RequestParam(defaultValue = Constants.DEFAULT_PAGE) @Min(0) int page,
			@Parameter(description = "Page size (1-100)") @RequestParam(defaultValue = Constants.DEFAULT_PAGE_SIZE) @Min(1) @Max(Constants.MAX_PAGE_SIZE) int size) {
		return routeService.findAll(page, size);
	}

	/**
	 * Finds a route.
	 *
	 * @param id the id
	 * @return the route
	 */
	@GetMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get a route", description = "Returns the route with the given id")
	@ApiResponse(responseCode = "200", description = "The route")
	@ApiResponse(responseCode = "404", description = "The route does not exist")
	public RouteDto findById(@Parameter(description = "Route id") @PathVariable Long id) {
		return routeService.findById(id);
	}

	/**
	 * Creates a route.
	 *
	 * @param request the data of the route
	 * @return the created route
	 */
	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Create a route",
			description = "Creates a route and asks the gateway to reload its routes. The name must be unique")
	@ApiResponse(responseCode = "201", description = "The route was created")
	@ApiResponse(responseCode = "409", description = "A route with that name already exists")
	public ResponseEntity<RouteDto> create(@Valid @RequestBody RouteRequestDto request) {
		RouteDto created = routeService.create(request);
		return ResponseUtils.created(created, created.id());
	}

	/**
	 * Updates a route.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated route
	 */
	@PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Update a route",
			description = "Replaces the data of a route and asks the gateway to reload its routes. "
					+ "A route that other rules refer to cannot be renamed")
	@ApiResponse(responseCode = "200", description = "The route was updated")
	@ApiResponse(responseCode = "404", description = "The route does not exist")
	@ApiResponse(responseCode = "409", description = "The new name is taken or the route is referenced by other rules")
	public RouteDto update(@Parameter(description = "Route id") @PathVariable Long id,
			@Valid @RequestBody RouteRequestDto request) {
		return routeService.update(id, request);
	}

	/**
	 * Deletes a route.
	 *
	 * @param id the id
	 */
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Delete a route",
			description = "Deletes a route and asks the gateway to reload its routes. "
					+ "A route that other rules refer to cannot be deleted")
	@ApiResponse(responseCode = "204", description = "The route was deleted")
	@ApiResponse(responseCode = "404", description = "The route does not exist")
	@ApiResponse(responseCode = "409", description = "The route is referenced by other rules")
	public void delete(@Parameter(description = "Route id") @PathVariable Long id) {
		routeService.delete(id);
	}

}
