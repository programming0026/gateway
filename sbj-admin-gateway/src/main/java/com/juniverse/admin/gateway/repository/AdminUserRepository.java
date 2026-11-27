package com.juniverse.admin.gateway.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.juniverse.admin.gateway.enums.UserRole;
import com.juniverse.admin.gateway.model.AdminUser;

/**
 * Repository of the users of the console.
 *
 * @author Java Universe
 */
public interface AdminUserRepository extends JpaRepository<AdminUser, Long> {

	/**
	 * Finds a user by its sign in name, ignoring the case.
	 *
	 * @param username the sign in name
	 * @return the user, if any
	 */
	Optional<AdminUser> findByUsernameIgnoreCase(String username);

	/**
	 * Checks whether a sign in name is already used, ignoring the case.
	 *
	 * @param username the sign in name
	 * @return {@code true} if it is used
	 */
	boolean existsByUsernameIgnoreCase(String username);

	/**
	 * Counts the active users that have a role.
	 *
	 * @param role the role
	 * @return the number of active users
	 */
	long countByRoleAndActiveTrue(UserRole role);

}
