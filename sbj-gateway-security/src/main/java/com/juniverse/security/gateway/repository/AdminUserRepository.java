package com.juniverse.security.gateway.repository;

import java.util.Optional;

import org.springframework.data.repository.Repository;

import com.juniverse.security.gateway.model.AdminUser;

/**
 * Read only repository of the users of the console.
 *
 * @author Java Universe
 */
public interface AdminUserRepository extends Repository<AdminUser, Long> {

	/**
	 * Finds a user by its sign in name, ignoring the case.
	 *
	 * @param username the sign in name
	 * @return the user, if any
	 */
	Optional<AdminUser> findByUsernameIgnoreCase(String username);

}
