package com.juniverse.admin.gateway.dto;

import com.juniverse.admin.gateway.enums.OpenApiImportMode;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Data to preview or run an import of an OpenAPI / Swagger document.
 *
 * @param url                  where to download the document (http or https), or null when {@code content} is sent
 * @param content              the document itself (JSON or YAML), or null when {@code url} is sent
 * @param routePrefix          the path prefix the API gets in the gateway, e.g. {@code /orders}
 * @param mode                 one route for the API, or one per operation
 * @param namePrefix           prefix of the route names (default: the title of the API)
 * @param targetUri            the service to call (http or https, with no path needed); default: the server of the document
 * @param applySecurity        create the API key security the document asks for (default true)
 * @param applyRequiredHeaders create the required headers the document asks for (default true)
 * @author Java Universe
 */
@Schema(description = "Data to preview or run the import of an OpenAPI (3.x) or Swagger (2.0) document")
public record OpenApiImportRequestDto(
		@Schema(description = "Where to download the document (http or https). Send this or content", example = "http://orders:8080/v3/api-docs")
		@Size(max = 2000) String url,
		@Schema(description = "The document itself, JSON or YAML (at most 5 MB). Send this or url")
		@Size(max = 5_000_000) String content,
		@Schema(description = "Path prefix the API gets in the gateway. It is removed before calling the service. Empty only when the server of the document has a base path",
				example = "/orders")
		@Size(max = 200) String routePrefix,
		@Schema(description = "PER_API creates one route for the whole API; PER_OPERATION one route for every method and path",
				example = "PER_API")
		@NotNull OpenApiImportMode mode,
		@Schema(description = "Prefix of the names of the routes. Default: the title of the API", example = "orders")
		@Size(max = 60) String namePrefix,
		@Schema(description = "Service to call. Default: the first server of the document. Required when the document has none or a relative one",
				example = "http://orders:8080")
		@Size(max = 255) String targetUri,
		@Schema(description = "Create the API key security the document asks for. Default true", example = "true")
		Boolean applySecurity,
		@Schema(description = "Create the required headers the document asks for. Default true", example = "true")
		Boolean applyRequiredHeaders) {

	/**
	 * Exactly one source must be given.
	 *
	 * @return true when only one of url and content is set
	 */
	@Schema(hidden = true)
	@AssertTrue(message = "send either url or content, not both and not none")
	public boolean isSourceConsistent() {
		boolean hasUrl = url != null && !url.isBlank();
		boolean hasContent = content != null && !content.isBlank();
		return hasUrl != hasContent;
	}
}
