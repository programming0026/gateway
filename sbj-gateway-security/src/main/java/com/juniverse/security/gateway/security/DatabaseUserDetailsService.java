package com.juniverse.security.gateway.security;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.juniverse.security.gateway.model.AdminUser;
import com.juniverse.security.gateway.repository.AdminUserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Loads the users of the console (the table of sbj-admin-gateway), so they sign in here with the same
 * name and password. A deactivated user is loaded as disabled.
 *
 * @author Java Universe
 */
@Service
@RequiredArgsConstructor
public class DatabaseUserDetailsService implements UserDetailsService {

	/** The user repository. */
	private final AdminUserRepository userRepository;

	/**
	 * Loads a user by its sign in name (case insensitive).
	 *
	 * @param username the sign in name
	 * @return the user
	 * @throws UsernameNotFoundException if there is no such user
	 */
	@Override
	public UserDetails loadUserByUsername(String username) {
		AdminUser user = userRepository.findByUsernameIgnoreCase(username)
				.orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
		return User.withUsername(user.getUsername()).password(user.getPasswordHash()).roles(user.getRole())
				.disabled(!user.isActive()).build();
	}

}
