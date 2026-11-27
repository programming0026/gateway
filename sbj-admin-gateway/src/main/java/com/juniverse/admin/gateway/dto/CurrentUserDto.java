package com.juniverse.admin.gateway.dto;

import com.juniverse.admin.gateway.enums.UserRole;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The signed in user, so the console knows what to offer.
 *
 * @author Java Universe
 */
@Schema(description = "The signed in user")
public record CurrentUserDto(
		@Schema(description = "Sign in name", example = "maria") String username,
		@Schema(description = "Role of the user", example = "USER") UserRole role) {
}
