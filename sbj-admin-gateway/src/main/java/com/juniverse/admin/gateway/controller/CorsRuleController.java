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
import com.juniverse.admin.gateway.dto.CorsRuleDto;
import com.juniverse.admin.gateway.dto.CorsRuleRequestDto;
import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.service.CorsRuleService;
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
 * REST endpoints to administer the CORS rules.
 *
 * @author Java Universe
 */
@RestController
@RequestMapping(Constants.CORS_RULES_PATH)
@RequiredArgsConstructor
@AdminApiResponses
@SecurityRequirement(name = Constants.BASIC_AUTH_SCHEME)
@Tag(name = "CORS rules",
		description = "Which web pages (origins) may call the gateway from a browser. A route's rule replaces the "
				+ "rule for every route; routes without any rule are not changed. A change makes the gateway "
				+ "reload its routes, so it is applied right away")
public class CorsRuleController {

	/** The CORS rule service. */
	private final CorsRuleService corsRuleService;

	/**
	 * Finds a page of rules.
	 *
	 * @param routeName the route to filter by
	 * @param page      the zero based page number
	 * @param size      the page size
	 * @return the page
	 */
	@GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "List CORS rules", description = "Returns a page of CORS rules ordered by id")
	@ApiResponse(responseCode = "200", description = "The page of rules")
	public PageDto<CorsRuleDto> findAll(
			@Parameter(description = "Only the rule of this route") @RequestParam(required = false) String routeName,
			@Parameter(description = "Zero based page number") @RequestParam(defaultValue = Constants.DEFAULT_PAGE) @Min(0) int page,
			@Parameter(description = "Page size (1-100)") @RequestParam(defaultValue = Constants.DEFAULT_PAGE_SIZE) @Min(1) @Max(Constants.MAX_PAGE_SIZE) int size) {
		return corsRuleService.findAll(routeName, page, size);
	}

	/**
	 * Finds a rule.
	 *
	 * @param id the id
	 * @return the rule
	 */
	@GetMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get a CORS rule", description = "Returns the CORS rule with the given id")
	@ApiResponse(responseCode = "200", description = "The rule")
	@ApiResponse(responseCode = "404", description = "The rule does not exist")
	public CorsRuleDto findById(@Parameter(description = "Rule id") @PathVariable Long id) {
		return corsRuleService.findById(id);
	}

	/**
	 * Creates a rule.
	 *
	 * @param request the data of the rule
	 * @return the created rule
	 */
	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Create a CORS rule",
			description = "Creates the CORS rule of a route, or of every route when the route is empty")
	@ApiResponse(responseCode = "201", description = "The rule was created")
	@ApiResponse(responseCode = "409", description = "The route (or every route) already has a rule")
	public ResponseEntity<CorsRuleDto> create(@Valid @RequestBody CorsRuleRequestDto request) {
		CorsRuleDto created = corsRuleService.create(request);
		return ResponseUtils.created(created, created.id());
	}

	/**
	 * Updates a rule.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated rule
	 */
	@PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Update a CORS rule", description = "Replaces the data of a CORS rule")
	@ApiResponse(responseCode = "200", description = "The rule was updated")
	@ApiResponse(responseCode = "404", description = "The rule does not exist")
	@ApiResponse(responseCode = "409", description = "The target route already has a rule")
	public CorsRuleDto update(@Parameter(description = "Rule id") @PathVariable Long id,
			@Valid @RequestBody CorsRuleRequestDto request) {
		return corsRuleService.update(id, request);
	}

	/**
	 * Deletes a rule.
	 *
	 * @param id the id
	 */
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Delete a CORS rule",
			description = "Deletes a rule; the route falls back to the rule for every route, if there is one")
	@ApiResponse(responseCode = "204", description = "The rule was deleted")
	@ApiResponse(responseCode = "404", description = "The rule does not exist")
	public void delete(@Parameter(description = "Rule id") @PathVariable Long id) {
		corsRuleService.delete(id);
	}
}
