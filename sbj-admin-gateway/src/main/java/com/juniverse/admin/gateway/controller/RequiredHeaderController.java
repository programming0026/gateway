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
import com.juniverse.admin.gateway.dto.RequiredHeaderDto;
import com.juniverse.admin.gateway.dto.RequiredHeaderRequestDto;
import com.juniverse.admin.gateway.service.RequiredHeaderService;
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
 * REST endpoints to administer the mandatory request headers.
 *
 * @author Java Universe
 */
@RestController
@RequestMapping(Constants.REQUIRED_HEADERS_PATH)
@RequiredArgsConstructor
@AdminApiResponses
@SecurityRequirement(name = Constants.BASIC_AUTH_SCHEME)
@Tag(name = "Required headers",
		description = "Headers every request must carry, global or per route, with an optional regular expression "
				+ "for the value. The gateway rejects requests that miss them with 400. "
				+ "A change makes the gateway drop its cached rules, so it is applied right away")
public class RequiredHeaderController {

	/** The required header service. */
	private final RequiredHeaderService requiredHeaderService;

	/**
	 * Finds a page of required headers.
	 *
	 * @param routeName the route to filter by
	 * @param page      the zero based page number
	 * @param size      the page size
	 * @return the page
	 */
	@GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "List required headers", description = "Returns a page of required headers ordered by id")
	@ApiResponse(responseCode = "200", description = "The page of required headers")
	public PageDto<RequiredHeaderDto> findAll(
			@Parameter(description = "Only the headers of this route") @RequestParam(required = false) String routeName,
			@Parameter(description = "Zero based page number") @RequestParam(defaultValue = Constants.DEFAULT_PAGE) @Min(0) int page,
			@Parameter(description = "Page size (1-100)") @RequestParam(defaultValue = Constants.DEFAULT_PAGE_SIZE) @Min(1) @Max(Constants.MAX_PAGE_SIZE) int size) {
		return requiredHeaderService.findAll(routeName, page, size);
	}

	/**
	 * Finds a required header.
	 *
	 * @param id the id
	 * @return the required header
	 */
	@GetMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get a required header", description = "Returns the required header with the given id")
	@ApiResponse(responseCode = "200", description = "The required header")
	@ApiResponse(responseCode = "404", description = "The required header does not exist")
	public RequiredHeaderDto findById(@Parameter(description = "Required header id") @PathVariable Long id) {
		return requiredHeaderService.findById(id);
	}

	/**
	 * Creates a required header.
	 *
	 * @param request the data of the required header
	 * @return the created required header
	 */
	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Create a required header",
			description = "Creates a required header. The route, when given, must exist")
	@ApiResponse(responseCode = "201", description = "The required header was created")
	public ResponseEntity<RequiredHeaderDto> create(@Valid @RequestBody RequiredHeaderRequestDto request) {
		RequiredHeaderDto created = requiredHeaderService.create(request);
		return ResponseUtils.created(created, created.id());
	}

	/**
	 * Updates a required header.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated required header
	 */
	@PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Update a required header", description = "Replaces the data of a required header")
	@ApiResponse(responseCode = "200", description = "The required header was updated")
	@ApiResponse(responseCode = "404", description = "The required header does not exist")
	public RequiredHeaderDto update(@Parameter(description = "Required header id") @PathVariable Long id,
			@Valid @RequestBody RequiredHeaderRequestDto request) {
		return requiredHeaderService.update(id, request);
	}

	/**
	 * Deletes a required header.
	 *
	 * @param id the id
	 */
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Delete a required header", description = "Deletes a required header")
	@ApiResponse(responseCode = "204", description = "The required header was deleted")
	@ApiResponse(responseCode = "404", description = "The required header does not exist")
	public void delete(@Parameter(description = "Required header id") @PathVariable Long id) {
		requiredHeaderService.delete(id);
	}

}
