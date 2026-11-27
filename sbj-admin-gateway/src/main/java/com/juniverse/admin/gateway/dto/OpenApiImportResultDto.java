package com.juniverse.admin.gateway.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * What an import did.
 *
 * @param createdRoutes     the names of the routes created
 * @param skippedRoutes     the names of the routes that already existed
 * @param securitiesCreated route securities created
 * @param headersCreated    required headers created
 * @param warnings          things of the document the gateway cannot use
 * @author Java Universe
 */
@Schema(description = "What an import did")
public record OpenApiImportResultDto(
		@Schema(description = "Names of the routes created") List<String> createdRoutes,
		@Schema(description = "Names of the routes that already existed and were skipped") List<String> skippedRoutes,
		@Schema(description = "Route securities created", example = "1") int securitiesCreated,
		@Schema(description = "Required headers created", example = "2") int headersCreated,
		@Schema(description = "Things of the document the gateway cannot use") List<String> warnings) {
}
