package com.juniverse.security.gateway.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.util.ReflectionTestUtils;

import com.juniverse.security.gateway.model.AdminUser;
import com.juniverse.security.gateway.repository.AdminUserRepository;

/**
 * Unit tests for {@link DatabaseUserDetailsService}.
 */
public class DatabaseUserDetailsServiceTest {

	private static AdminUser user(String username, String role, boolean active) {
		AdminUser user = new AdminUser();
		ReflectionTestUtils.setField(user, "username", username);
		ReflectionTestUtils.setField(user, "passwordHash", "{noop}secret");
		ReflectionTestUtils.setField(user, "role", role);
		ReflectionTestUtils.setField(user, "active", active);
		return user;
	}

	@Test
	public void loadsTheUserWithItsRoleAndHash() {
		AdminUserRepository repository = mock(AdminUserRepository.class);
		when(repository.findByUsernameIgnoreCase("Maria")).thenReturn(Optional.of(user("maria", "USER", true)));

		UserDetails details = new DatabaseUserDetailsService(repository).loadUserByUsername("Maria");

		assertEquals("maria", details.getUsername());
		assertEquals("{noop}secret", details.getPassword());
		assertEquals("ROLE_USER", details.getAuthorities().iterator().next().getAuthority());
		assertTrue(details.isEnabled());
	}

	@Test
	public void aDeactivatedUserIsDisabledAndAnUnknownOneIsNotFound() {
		AdminUserRepository repository = mock(AdminUserRepository.class);
		when(repository.findByUsernameIgnoreCase("off")).thenReturn(Optional.of(user("off", "ADMIN", false)));
		when(repository.findByUsernameIgnoreCase("nobody")).thenReturn(Optional.empty());
		DatabaseUserDetailsService service = new DatabaseUserDetailsService(repository);

		assertFalse(service.loadUserByUsername("off").isEnabled());
		assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("nobody"));
	}

}
