package com.juniverse.security.gateway.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A newly generated API key. It is the only response that contains the key value.
 *
 * @param apiKey the key value (shown only once)
 * @param key    the key data
 * @author Java Universe
 */
@Schema(description = "A newly generated API key. This is the ONLY time the key value is returned: store it now")
public record ApiKeyCreatedDto(
		@Schema(description = "The key value. Clients send it in the X-API-Key header. It cannot be retrieved again",
				example = "sbj_Zm9vYmFyYmF6cXV4...") String apiKey,
		@Schema(description = "The key data") ApiKeyDto key) {

	/**
	 * Hides the key from logs.
	 *
	 * @return the text representation
	 */
	@Override
	public String toString() {
		return "ApiKeyCreatedDto[apiKey=***, key=" + key + "]";
	}

}
