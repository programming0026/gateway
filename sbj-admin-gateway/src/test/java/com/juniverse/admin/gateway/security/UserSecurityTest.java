package com.juniverse.admin.gateway.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.juniverse.admin.gateway.config.AdminUserBootstrapRunner;
import com.juniverse.admin.gateway.enums.UserRole;
import com.juniverse.admin.gateway.model.AdminUser;
import com.juniverse.admin.gateway.repository.AdminUserRepository;
import com.juniverse.admin.gateway.util.Constants;

/**
 * Unit tests of the loading of the users and of the creation of the first administrator.
 */
public class UserSecurityTest {

	private AdminUserRepository repository;

	private PasswordEncoder encoder;

	@BeforeEach
	public void setUp() {
		repository = mock(AdminUserRepository.class);
		encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	private static AdminUser user(String username, UserRole role, boolean active) {
		AdminUser user = new AdminUser();
		user.setUsername(username);
		user.setRole(role);
		user.setActive(active);
		user.setPasswordHash("{noop}secret");
		return user;
	}

	@Test
	public void loadsAUserWithItsRole() {
		when(repository.findByUsernameIgnoreCase("Maria")).thenReturn(Optional.of(user("maria", UserRole.USER, true)));

		UserDetails details = new DatabaseUserDetailsService(repository).loadUserByUsername("Maria");

		assertEquals("maria", details.getUsername());
		assertTrue(details.isEnabled());
		assertEquals("ROLE_USER", details.getAuthorities().iterator().next().getAuthority());
	}

	@Test
	public void aDeactivatedUserIsLoadedAsDisabled() {
		when(repository.findByUsernameIgnoreCase("off")).thenReturn(Optional.of(user("off", UserRole.ADMIN, false)));

		assertFalse(new DatabaseUserDetailsService(repository).loadUserByUsername("off").isEnabled());
	}

	@Test
	public void anUnknownUserIsNotFound() {
		when(repository.findByUsernameIgnoreCase("nobody")).thenReturn(Optional.empty());

		assertThrows(UsernameNotFoundException.class,
				() -> new DatabaseUserDetailsService(repository).loadUserByUsername("nobody"));
	}

	private AdminUserBootstrapRunner runner(String username, String password) {
		AdminUserBootstrapRunner runner = new AdminUserBootstrapRunner(repository, encoder);
		ReflectionTestUtils.setField(runner, "username", username);
		ReflectionTestUtils.setField(runner, "password", password);
		return runner;
	}

	@Test
	public void createsTheFirstAdministratorWhenThereAreNoUsers() {
		when(repository.count()).thenReturn(0L);

		runner(" root ", "first-password").run(new DefaultApplicationArguments());

		ArgumentCaptor<AdminUser> captor = ArgumentCaptor.forClass(AdminUser.class);
		verify(repository).save(captor.capture());
		assertEquals("root", captor.getValue().getUsername());
		assertEquals(UserRole.ADMIN, captor.getValue().getRole());
		assertTrue(encoder.matches("first-password", captor.getValue().getPasswordHash()));
	}

	@Test
	public void doesNothingWhenThereAreUsersWhateverTheSettingsSay() {
		when(repository.count()).thenReturn(3L);

		runner("root", "changed-in-the-settings").run(new DefaultApplicationArguments());

		verify(repository, never()).save(any());
	}

	@Test
	public void failsToStartWithoutUsersAndWithoutCredentials() {
		when(repository.count()).thenReturn(0L);

		IllegalStateException error = assertThrows(IllegalStateException.class,
				() -> runner("root", "").run(new DefaultApplicationArguments()));

		assertEquals(Constants.ADMIN_NOT_CONFIGURED_MESSAGE, error.getMessage());
	}

}
