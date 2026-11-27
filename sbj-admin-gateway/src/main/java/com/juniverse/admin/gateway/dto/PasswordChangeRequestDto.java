package com.juniverse.admin.gateway.dto;

import com.juniverse.admin.gateway.util.Constants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Data to change the password of a user, who does not need to be signed in: the current password is
 * checked instead.
 *
 * @author Java Universe
 */
@Schema(description = "Data to change the own password")
public record PasswordChangeRequestDto(
		@Schema(description = "Sign in name", example = "maria") @NotBlank @Size(max = Constants.USERNAME_MAX_LENGTH)
		String username,
		@Schema(description = "Current password", example = "the-old-password") @NotBlank
		@Size(max = Constants.PASSWORD_MAX_LENGTH) String currentPassword,
		@Schema(description = "New password (8-72 characters), different from the current one",
				example = "a-new-long-password")
		@NotBlank @Size(min = Constants.PASSWORD_MIN_LENGTH, max = Constants.PASSWORD_MAX_LENGTH)
		String newPassword) {
}
