package com.juniverse.admin.gateway.service;

import com.juniverse.admin.gateway.dto.CurrentUserDto;
import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.dto.PasswordChangeRequestDto;
import com.juniverse.admin.gateway.dto.UserDto;
import com.juniverse.admin.gateway.dto.UserRequestDto;

/**
 * Administers the users of the web console.
 *
 * @author Java Universe
 */
public interface UserService {

	/**
	 * Finds a page of users.
	 *
	 * @param page the zero based page number
	 * @param size the page size
	 * @return the page
	 */
	PageDto<UserDto> findAll(int page, int size);

	/**
	 * Finds a user.
	 *
	 * @param id the id
	 * @return the user
	 */
	UserDto findById(Long id);

	/**
	 * Creates a user. The sign in name must be free and the password is required.
	 *
	 * @param request the data of the user
	 * @return the created user
	 */
	UserDto create(UserRequestDto request);

	/**
	 * Updates the role, the state and, when given, the password of a user. The sign in name does not
	 * change. The last active administrator cannot be demoted or deactivated, and nobody can deactivate
	 * themselves.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @param actor   the user who makes the change
	 * @return the updated user
	 */
	UserDto update(Long id, UserRequestDto request, String actor);

	/**
	 * Deletes a user. The last active administrator and the own user cannot be deleted.
	 *
	 * @param id    the id
	 * @param actor the user who makes the change
	 */
	void delete(Long id, String actor);

	/**
	 * Changes the password of a user after checking the current one. A wrong user, a wrong password and
	 * a deactivated user all answer the same error.
	 *
	 * @param request the sign in name, the current password and the new password
	 */
	void changePassword(PasswordChangeRequestDto request);

	/**
	 * Gives the data of a signed in user.
	 *
	 * @param username the sign in name
	 * @return the user
	 */
	CurrentUserDto current(String username);

}
