package com.juniverse.admin.gateway.dto;

import java.time.Instant;

import com.juniverse.admin.gateway.enums.UserRole;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A user of the web console. The password is never returned.
 *
 * @author Java Universe
 */
@Schema(description = "A user of the web console")
public record UserDto(
		@Schema(description = "User id", example = "1") Long id,
		@Schema(description = "Sign in name", example = "maria") String username,
		@Schema(description = "ADMIN manages everything including the users; USER manages the gateway only",
				example = "USER") UserRole role,
		@Schema(description = "Whether the user can sign in", example = "true") boolean active,
		@Schema(description = "Creation date and time (UTC)") Instant creationDatetime,
		@Schema(description = "Last modification date and time (UTC)") Instant modificationDatetime) {
}
