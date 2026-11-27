package com.juniverse.admin.gateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.juniverse.admin.gateway.documentation.AdminApiResponses;
import com.juniverse.admin.gateway.dto.CurrentUserDto;
import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.dto.PasswordChangeRequestDto;
import com.juniverse.admin.gateway.dto.UserDto;
import com.juniverse.admin.gateway.dto.UserRequestDto;
import com.juniverse.admin.gateway.service.UserService;
import com.juniverse.admin.gateway.util.Constants;
import com.juniverse.admin.gateway.util.ResponseUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;

/**
 * REST endpoints to administer the users of the web console. Only the administrators can manage the
 * users; any signed in user can read their own data, and anyone can change their password by proving the
 * current one.
 *
 * @author Java Universe
 */
@RestController
@RequestMapping(Constants.USERS_PATH)
@RequiredArgsConstructor
@AdminApiResponses
@SecurityRequirement(name = Constants.BASIC_AUTH_SCHEME)
@Tag(name = "Users",
		description = "Users of the web console. Only administrators (role ADMIN) can list, create, update and "
				+ "delete them. A user with the role USER manages the gateway but not the users")
public class UserController {

	/** The user service. */
	private final UserService userService;

	/**
	 * Finds a page of users.
	 *
	 * @param page the zero based page number
	 * @param size the page size
	 * @return the page
	 */
	@GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "List users", description = "Returns a page of users ordered by id. Administrators only")
	@ApiResponse(responseCode = "200", description = "The page of users")
	public PageDto<UserDto> findAll(
			@Parameter(description = "Zero based page number") @RequestParam(defaultValue = Constants.DEFAULT_PAGE) @Min(0) int page,
			@Parameter(description = "Page size (1-100)") @RequestParam(defaultValue = Constants.DEFAULT_PAGE_SIZE) @Min(1) @Max(Constants.MAX_PAGE_SIZE) int size) {
		return userService.findAll(page, size);
	}

	/**
	 * Gives the data of the signed in user.
	 *
	 * @param authentication the signed in user
	 * @return the user name and role
	 */
	@GetMapping(path = "/me", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get the signed in user",
			description = "Returns the name and the role of the signed in user. Any role")
	@ApiResponse(responseCode = "200", description = "The signed in user")
	public CurrentUserDto current(Authentication authentication) {
		return userService.current(authentication.getName());
	}

	/**
	 * Finds a user.
	 *
	 * @param id the id
	 * @return the user
	 */
	@GetMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Get a user", description = "Returns the user with the given id. Administrators only")
	@ApiResponse(responseCode = "200", description = "The user")
	@ApiResponse(responseCode = "404", description = "The user does not exist")
	public UserDto findById(@Parameter(description = "User id") @PathVariable Long id) {
		return userService.findById(id);
	}

	/**
	 * Creates a user.
	 *
	 * @param request the data of the user
	 * @return the created user
	 */
	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Create a user",
			description = "Creates a user with the given password. Administrators only")
	@ApiResponse(responseCode = "201", description = "The user was created")
	@ApiResponse(responseCode = "409", description = "A user with that name already exists")
	public ResponseEntity<UserDto> create(@Valid @RequestBody UserRequestDto request) {
		UserDto created = userService.create(request);
		return ResponseUtils.created(created, created.id());
	}

	/**
	 * Updates a user.
	 *
	 * @param id             the id
	 * @param request        the new data
	 * @param authentication the signed in user
	 * @return the updated user
	 */
	@PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Update a user",
			description = "Changes the role, the state and, when given, the password of a user. The name does not "
					+ "change. The last active administrator cannot be demoted or deactivated. Administrators only")
	@ApiResponse(responseCode = "200", description = "The user was updated")
	@ApiResponse(responseCode = "404", description = "The user does not exist")
	@ApiResponse(responseCode = "409", description = "It would leave the console without an active administrator")
	public UserDto update(@Parameter(description = "User id") @PathVariable Long id,
			@Valid @RequestBody UserRequestDto request, Authentication authentication) {
		return userService.update(id, request, authentication.getName());
	}

	/**
	 * Deletes a user.
	 *
	 * @param id             the id
	 * @param authentication the signed in user
	 */
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Delete a user",
			description = "Deletes a user. You cannot delete yourself or the last active administrator. "
					+ "Administrators only")
	@ApiResponse(responseCode = "204", description = "The user was deleted")
	@ApiResponse(responseCode = "404", description = "The user does not exist")
	@ApiResponse(responseCode = "409", description = "It would leave the console without an active administrator")
	public void delete(@Parameter(description = "User id") @PathVariable Long id, Authentication authentication) {
		userService.delete(id, authentication.getName());
	}

	/**
	 * Changes a password.
	 *
	 * @param request the sign in name, the current password and the new password
	 */
	@PostMapping(path = "/change-password", consumes = MediaType.APPLICATION_JSON_VALUE)
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Change a password",
			description = "Public: it does not need to be signed in, the current password is checked instead. "
					+ "A wrong user, a wrong password and a deactivated user answer the same 401")
	@ApiResponse(responseCode = "204", description = "The password was changed")
	@ApiResponse(responseCode = "400", description = "The new password is not valid or equals the current one")
	@ApiResponse(responseCode = "401", description = "The user or the current password is not valid")
	public void changePassword(@Valid @RequestBody PasswordChangeRequestDto request) {
		userService.changePassword(request);
	}

}
