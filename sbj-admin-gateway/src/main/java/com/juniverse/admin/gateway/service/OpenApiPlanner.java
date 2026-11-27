package com.juniverse.admin.gateway.service;

import java.util.Map;
import java.util.Set;

import com.juniverse.admin.gateway.dto.OpenApiImportRequestDto;
import com.juniverse.admin.gateway.dto.OpenApiPlanDto;
import com.juniverse.admin.gateway.dto.ParsedApiDto;

/**
 * Decides which routes an OpenAPI document becomes. It reads nothing from the database and writes
 * nothing, so it is the same for the preview and for the import.
 *
 * @author Java Universe
 */
public interface OpenApiPlanner {

	/**
	 * Plans the import.
	 *
	 * @param api            the parsed document
	 * @param request        what the user asked for
	 * @param existingNames  the names of the routes that exist
	 * @param existingRoutes the names of the routes that exist by what they match (see {@code OpenApiPlannerImpl#routeKey})
	 * @return the plan; fails with a 400 when the request cannot be planned
	 */
	OpenApiPlanDto plan(ParsedApiDto api, OpenApiImportRequestDto request, Set<String> existingNames,
			Map<String, String> existingRoutes);
}
