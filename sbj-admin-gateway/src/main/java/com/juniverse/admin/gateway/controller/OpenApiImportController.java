package com.juniverse.admin.gateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.juniverse.admin.gateway.documentation.AdminApiResponses;
import com.juniverse.admin.gateway.dto.OpenApiImportRequestDto;
import com.juniverse.admin.gateway.dto.OpenApiImportResultDto;
import com.juniverse.admin.gateway.dto.OpenApiPlanDto;
import com.juniverse.admin.gateway.service.OpenApiImportService;
import com.juniverse.admin.gateway.util.Constants;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * REST endpoints to create routes from an OpenAPI / Swagger document.
 *
 * @author Java Universe
 */
@RestController
@RequestMapping(Constants.API_BASE_PATH)
@RequiredArgsConstructor
@AdminApiResponses
@SecurityRequirement(name = Constants.BASIC_AUTH_SCHEME)
@Tag(name = "OpenAPI import",
		description = "Creates routes from an OpenAPI (3.x) or Swagger (2.0) document, sent as text or downloaded from "
				+ "a URL. Preview first: it shows what would be created and changes nothing. Routes that need security "
				+ "the gateway cannot infer are created disabled")
public class OpenApiImportController {

	/** The import service. */
	private final OpenApiImportService openApiImportService;

	/**
	 * Shows what an import would do.
	 *
	 * @param request the document and the options
	 * @return the plan
	 */
	@PostMapping(path = "/openapi-previews", consumes = MediaType.APPLICATION_JSON_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Preview an OpenAPI import",
			description = "Reads the document and returns the routes (with their security and required headers) the "
					+ "import would create, and which ones already exist. It changes nothing")
	@ApiResponse(responseCode = "200", description = "The plan")
	@ApiResponse(responseCode = "400", description = "The document or the options are not valid, or the URL is not allowed")
	public OpenApiPlanDto preview(@Valid @RequestBody OpenApiImportRequestDto request) {
		return openApiImportService.preview(request);
	}

	/**
	 * Creates the routes of the document.
	 *
	 * @param request the document and the options
	 * @return what was created
	 */
	@PostMapping(path = "/openapi-imports", consumes = MediaType.APPLICATION_JSON_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Import an OpenAPI document",
			description = "Creates the routes of the preview that do not exist yet, with the API key security and the "
					+ "required headers the document asks for. All or nothing; the gateway applies it right away")
	@ApiResponse(responseCode = "201", description = "What was created")
	@ApiResponse(responseCode = "400", description = "The document or the options are not valid, or the URL is not allowed")
	public OpenApiImportResultDto importRoutes(@Valid @RequestBody OpenApiImportRequestDto request) {
		return openApiImportService.importRoutes(request);
	}
}
