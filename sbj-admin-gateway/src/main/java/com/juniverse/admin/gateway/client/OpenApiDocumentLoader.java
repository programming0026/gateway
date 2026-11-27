package com.juniverse.admin.gateway.client;

/**
 * Downloads an OpenAPI document.
 *
 * @author Java Universe
 */
public interface OpenApiDocumentLoader {

	/**
	 * Downloads the document.
	 *
	 * @param url the http or https address
	 * @return the text of the document
	 */
	String load(String url);
}
