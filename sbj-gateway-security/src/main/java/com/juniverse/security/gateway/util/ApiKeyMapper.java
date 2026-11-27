package com.juniverse.security.gateway.util;

import com.juniverse.security.gateway.dto.ApiKeyDto;
import com.juniverse.security.gateway.model.ApiKey;

/**
 * Converts API key entities into DTOs. Neither the key nor its hash is ever included.
 *
 * @author Java Universe
 */
public final class ApiKeyMapper {

	/**
	 * Instantiates a new API key mapper. Not intended to be instantiated.
	 */
	private ApiKeyMapper() {
		throw new UnsupportedOperationException("Utility class");
	}

	/**
	 * Converts the entity into a DTO.
	 *
	 * @param apiKey the entity
	 * @return the DTO
	 */
	public static ApiKeyDto toDto(ApiKey apiKey) {
		return new ApiKeyDto(apiKey.getId(), apiKey.getRouteName(), TimeUtils.toInstant(apiKey.getExpirationDatetime()),
				apiKey.isActive(), TimeUtils.toInstant(apiKey.getCreationDatetime()),
				TimeUtils.toInstant(apiKey.getModificationDatetime()));
	}

}
