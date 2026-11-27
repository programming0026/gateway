package com.juniverse.admin.gateway.dto;

import java.util.List;

/**
 * What the import needs from an OpenAPI / Swagger document.
 *
 * @param title      the title of the API
 * @param version    the version of the API, or null
 * @param serverUrl  the first server, with its variables replaced by their defaults; may be relative or null
 * @param operations the operations
 * @param warnings   things of the document the gateway cannot use
 * @author Java Universe
 */
public record ParsedApiDto(String title, String version, String serverUrl, List<ParsedOperationDto> operations,
		List<String> warnings) {
}
