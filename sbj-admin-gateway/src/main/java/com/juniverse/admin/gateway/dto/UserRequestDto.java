package com.juniverse.admin.gateway.dto;

import com.juniverse.admin.gateway.enums.UserRole;
import com.juniverse.admin.gateway.util.Constants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Data to create or update a user of the console.
 *
 * @author Java Universe
 */
@Schema(description = "Data to create or update a user of the web console")
public record UserRequestDto(
		@Schema(description = "Sign in name. It cannot be changed once the user is created", example = "maria")
		@NotBlank @Size(min = Constants.USERNAME_MIN_LENGTH, max = Constants.USERNAME_MAX_LENGTH)
		@Pattern(regexp = Constants.USERNAME_PATTERN, message = Constants.USERNAME_PATTERN_MESSAGE) String username,
		@Schema(description = "Password (8-72 characters). Required when creating; when updating, empty keeps "
				+ "the current one", example = "a-long-password")
		@Size(min = Constants.PASSWORD_MIN_LENGTH, max = Constants.PASSWORD_MAX_LENGTH) String password,
		@Schema(description = "ADMIN manages everything including the users; USER manages the gateway only",
				example = "USER") @NotNull UserRole role,
		@Schema(description = "Whether the user can sign in. Defaults to true on create and keeps the current "
				+ "value on update", example = "true") Boolean active) {
}
