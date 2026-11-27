package com.juniverse.admin.gateway.service;

import com.juniverse.admin.gateway.dto.OpenApiImportRequestDto;
import com.juniverse.admin.gateway.dto.OpenApiImportResultDto;
import com.juniverse.admin.gateway.dto.OpenApiPlanDto;

/**
 * Creates routes from an OpenAPI / Swagger document.
 *
 * @author Java Universe
 */
public interface OpenApiImportService {

	/**
	 * Shows what an import would do, without doing it.
	 *
	 * @param request the document and the options
	 * @return the plan
	 */
	OpenApiPlanDto preview(OpenApiImportRequestDto request);

	/**
	 * Creates the routes (and their security and required headers) of the plan that do not exist yet,
	 * all or nothing.
	 *
	 * @param request the document and the options
	 * @return what was created
	 */
	OpenApiImportResultDto importRoutes(OpenApiImportRequestDto request);
}
