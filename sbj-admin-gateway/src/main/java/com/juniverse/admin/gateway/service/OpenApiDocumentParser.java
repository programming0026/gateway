package com.juniverse.admin.gateway.service;

import com.juniverse.admin.gateway.dto.ParsedApiDto;

/**
 * Reads what the import needs from an OpenAPI / Swagger document.
 *
 * @author Java Universe
 */
public interface OpenApiDocumentParser {

	/**
	 * Parses a document.
	 *
	 * @param text the document, JSON or YAML
	 * @return what the import needs; fails with a 400 when the text is not an OpenAPI document
	 */
	ParsedApiDto parse(String text);
}
