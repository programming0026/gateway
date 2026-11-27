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
import com.juniverse.admin.gateway.dto.IpRangeRuleDto;
import com.juniverse.admin.gateway.dto.IpRangeRuleRequestDto;
import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.service.IpRangeRuleService;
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
 * REST endpoints to administer the IP range (CIDR) allow and deny rules.
 *
 * @author Java Universe
 */
@RestController
@RequestMapping(Constants.IP_RANGE_RULES_PATH)
@RequiredArgsConstructor
@AdminApiResponses
@SecurityRequirement(name = Constants.BASIC_AUTH_SCHEME)
@Tag(name = "IP range rules",
		description = "CIDR allow/deny rules, global or per route. DENY always wins; ALLOW rules restrict a route "
				+ "to the listed ranges. To block a single IP create a global DENY rule with that IP. "
				+ "A change makes the gateway drop its cached rules, so it is applied right away")
public class IpRangeRuleController {

	/** The IP range rule service. */
	private final IpRangeRuleService ipRangeRuleService;

	/**
	 * Finds a page of rules.
	 *
	 * @param routeName the route to filter by
	 * @param page      the zero based page number
	 * @param size      the page size
	 * @return the page
	 */
	@GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "List IP range rules", description = "Returns a page of rules ordered by id")
	@ApiResponse(responseCode = "200", description = "The page of rules")
	public PageDto<IpRangeRuleDto> findAll(
			@Parameter(description = "Only the rules of this route") @RequestParam(required = false) String routeName,
			@Parameter(description = "Zero based page number") @RequestParam(defaultValue = Constants.DEFAULT_PAGE) @Min(0) int page,
			@Parameter(description = "Page size (1-100)") @RequestParam(defaultValue = Constants.DEFAULT_PAGE_SIZE) @Min(1) @Max(Constants.MAX_PAGE_SIZE) int size) {
		return ipRangeRuleService.findAll(routeName, page, size);
	}

	/**
	 * Finds a rule.
	 *
	 * @param id the id
	 * @return the rule
	 */
	@GetMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get an IP range rule", description = "Returns the rule with the given id")
	@ApiResponse(responseCode = "200", description = "The rule")
	@ApiResponse(responseCode = "404", description = "The rule does not exist")
	public IpRangeRuleDto findById(@Parameter(description = "Rule id") @PathVariable Long id) {
		return ipRangeRuleService.findById(id);
	}

	/**
	 * Creates a rule.
	 *
	 * @param request the data of the rule
	 * @return the created rule
	 */
	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Create an IP range rule",
			description = "Creates a rule. The route, when given, must exist")
	@ApiResponse(responseCode = "201", description = "The rule was created")
	public ResponseEntity<IpRangeRuleDto> create(@Valid @RequestBody IpRangeRuleRequestDto request) {
		IpRangeRuleDto created = ipRangeRuleService.create(request);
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
	@Operation(summary = "Update an IP range rule", description = "Replaces the data of a rule")
	@ApiResponse(responseCode = "200", description = "The rule was updated")
	@ApiResponse(responseCode = "404", description = "The rule does not exist")
	public IpRangeRuleDto update(@Parameter(description = "Rule id") @PathVariable Long id,
			@Valid @RequestBody IpRangeRuleRequestDto request) {
		return ipRangeRuleService.update(id, request);
	}

	/**
	 * Deletes a rule.
	 *
	 * @param id the id
	 */
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Delete an IP range rule", description = "Deletes a rule")
	@ApiResponse(responseCode = "204", description = "The rule was deleted")
	@ApiResponse(responseCode = "404", description = "The rule does not exist")
	public void delete(@Parameter(description = "Rule id") @PathVariable Long id) {
		ipRangeRuleService.delete(id);
	}

}
