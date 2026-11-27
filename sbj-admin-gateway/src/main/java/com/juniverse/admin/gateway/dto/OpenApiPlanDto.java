package com.juniverse.admin.gateway.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * What an import would do, without doing it.
 *
 * @param title        the title of the API
 * @param version      the version of the API
 * @param items        the routes
 * @param warnings     things of the document the gateway cannot use
 * @param newCount     routes that would be created
 * @param skippedCount routes that already exist and would be skipped
 * @author Java Universe
 */
@Schema(description = "What an import would do, without doing it")
public record OpenApiPlanDto(
		@Schema(description = "Title of the API", example = "Orders API") String title,
		@Schema(description = "Version of the API", example = "1.2.0") String version,
		@Schema(description = "The routes") List<OpenApiRouteItemDto> items,
		@Schema(description = "Things of the document the gateway cannot use") List<String> warnings,
		@Schema(description = "Routes that would be created", example = "5") int newCount,
		@Schema(description = "Routes that already exist and would be skipped", example = "0") int skippedCount) {
}
