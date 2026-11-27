package com.juniverse.admin.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.juniverse.admin.gateway.dto.CurrentUserDto;
import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.dto.PasswordChangeRequestDto;
import com.juniverse.admin.gateway.dto.UserDto;
import com.juniverse.admin.gateway.dto.UserRequestDto;
import com.juniverse.admin.gateway.enums.UserRole;
import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.model.AdminUser;
import com.juniverse.admin.gateway.repository.AdminUserRepository;
import com.juniverse.admin.gateway.security.LoginAttemptService;
import com.juniverse.admin.gateway.util.Constants;

/**
 * Unit tests for {@link UserServiceImpl}.
 */
public class UserServiceImplTest {

	private AdminUserRepository repository;

	private PasswordEncoder encoder;

	private UserServiceImpl service;

	private LoginAttemptService attempts;

	@BeforeEach
	public void setUp() {
		repository = mock(AdminUserRepository.class);
		encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
		attempts = new LoginAttemptService(3, 15);
		service = new UserServiceImpl(repository, encoder, attempts);
		when(repository.save(any(AdminUser.class))).thenAnswer(invocation -> {
			AdminUser user = invocation.getArgument(0);
			if (user.getId() == null) {
				user.setId(10L);
			}
			user.setCreationDatetime(LocalDateTime.of(2026, 1, 1, 0, 0));
			return user;
		});
	}

	private AdminUser user(Long id, String username, UserRole role, boolean active, String password) {
		AdminUser user = new AdminUser();
		user.setId(id);
		user.setUsername(username);
		user.setRole(role);
		user.setActive(active);
		user.setPasswordHash(encoder.encode(password));
		user.setCreationDatetime(LocalDateTime.of(2026, 1, 1, 0, 0));
		return user;
	}

	private static UserRequestDto request(String username, String password, UserRole role, Boolean active) {
		return new UserRequestDto(username, password, role, active);
	}

	private ServicioException failure(Runnable action) {
		return assertThrows(ServicioException.class, action::run);
	}

	@Test
	public void listsUsersWithoutTheirPasswords() {
		AdminUser maria = user(1L, "maria", UserRole.USER, true, "password-1");
		when(repository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(maria)));

		PageDto<UserDto> page = service.findAll(0, 10);

		assertEquals(1, page.content().size());
		assertEquals("maria", page.content().get(0).username());
		assertEquals(UserRole.USER, page.content().get(0).role());
	}

	@Test
	public void createsAUserStoringOnlyTheHashOfThePassword() {
		when(repository.existsByUsernameIgnoreCase("maria")).thenReturn(false);

		UserDto created = service.create(request(" maria ", "password-1", UserRole.USER, null));

		ArgumentCaptor<AdminUser> captor = ArgumentCaptor.forClass(AdminUser.class);
		verify(repository).save(captor.capture());
		AdminUser stored = captor.getValue();
		assertEquals("maria", stored.getUsername());
		assertNotEquals("password-1", stored.getPasswordHash());
		assertTrue(encoder.matches("password-1", stored.getPasswordHash()));
		assertTrue(stored.isActive());
		assertEquals(UserRole.USER, created.role());
	}

	@Test
	public void refusesAUserNameThatIsAlreadyUsed() {
		when(repository.existsByUsernameIgnoreCase("maria")).thenReturn(true);

		ServicioException error = failure(() -> service.create(request("maria", "password-1", UserRole.USER, null)));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
		assertEquals(Constants.USERNAME_TAKEN_MESSAGE, error.getMessage());
		verify(repository, never()).save(any());
	}

	@Test
	public void needsAPasswordToCreateAUser() {
		ServicioException error = failure(() -> service.create(request("maria", " ", UserRole.USER, null)));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		assertEquals(Constants.PASSWORD_REQUIRED_MESSAGE, error.getMessage());
	}

	@Test
	public void updatesTheRoleAndKeepsThePasswordWhenNoneIsGiven() {
		AdminUser maria = user(2L, "maria", UserRole.USER, true, "password-1");
		String before = maria.getPasswordHash();
		when(repository.findById(2L)).thenReturn(Optional.of(maria));

		UserDto updated = service.update(2L, request("ignored", null, UserRole.ADMIN, null), "root");

		assertEquals(UserRole.ADMIN, updated.role());
		assertEquals("maria", updated.username());
		assertEquals(before, maria.getPasswordHash());
		assertTrue(maria.isActive());
	}

	@Test
	public void resetsThePasswordWhenOneIsGiven() {
		AdminUser maria = user(2L, "maria", UserRole.USER, true, "password-1");
		when(repository.findById(2L)).thenReturn(Optional.of(maria));

		service.update(2L, request("maria", "another-password", UserRole.USER, true), "root");

		assertTrue(encoder.matches("another-password", maria.getPasswordHash()));
	}

	@Test
	public void theLastActiveAdministratorCannotBeDemotedOrDeactivated() {
		AdminUser root = user(1L, "root", UserRole.ADMIN, true, "password-1");
		when(repository.findById(1L)).thenReturn(Optional.of(root));
		when(repository.countByRoleAndActiveTrue(UserRole.ADMIN)).thenReturn(1L);

		ServicioException demote = failure(() -> service.update(1L, request("root", null, UserRole.USER, null), "other"));
		ServicioException deactivate = failure(
				() -> service.update(1L, request("root", null, UserRole.ADMIN, false), "other"));

		assertEquals(Constants.LAST_ADMIN_MESSAGE, demote.getMessage());
		assertEquals(Constants.LAST_ADMIN_MESSAGE, deactivate.getMessage());
		assertEquals(HttpStatus.CONFLICT, demote.getStatus());
	}

	@Test
	public void anAdministratorCanBeDemotedWhenThereIsAnotherOne() {
		AdminUser ana = user(3L, "ana", UserRole.ADMIN, true, "password-1");
		when(repository.findById(3L)).thenReturn(Optional.of(ana));
		when(repository.countByRoleAndActiveTrue(UserRole.ADMIN)).thenReturn(2L);

		assertEquals(UserRole.USER, service.update(3L, request("ana", null, UserRole.USER, null), "root").role());
	}

	@Test
	public void nobodyCanDeactivateOrDeleteThemselves() {
		AdminUser root = user(1L, "Root", UserRole.ADMIN, true, "password-1");
		when(repository.findById(1L)).thenReturn(Optional.of(root));
		when(repository.countByRoleAndActiveTrue(UserRole.ADMIN)).thenReturn(5L);

		ServicioException deactivate = failure(() -> service.update(1L, request("Root", null, UserRole.ADMIN, false), "root"));
		ServicioException delete = failure(() -> service.delete(1L, "ROOT"));

		assertEquals(Constants.OWN_USER_MESSAGE, deactivate.getMessage());
		assertEquals(Constants.OWN_USER_MESSAGE, delete.getMessage());
		verify(repository, never()).delete(any());
	}

	@Test
	public void deletesAUserButNotTheLastAdministrator() {
		AdminUser maria = user(2L, "maria", UserRole.USER, true, "password-1");
		AdminUser root = user(1L, "root", UserRole.ADMIN, true, "password-1");
		when(repository.findById(2L)).thenReturn(Optional.of(maria));
		when(repository.findById(1L)).thenReturn(Optional.of(root));
		when(repository.countByRoleAndActiveTrue(UserRole.ADMIN)).thenReturn(1L);

		service.delete(2L, "root");
		ServicioException error = failure(() -> service.delete(1L, "someone"));

		verify(repository).delete(maria);
		assertEquals(Constants.LAST_ADMIN_MESSAGE, error.getMessage());
	}

	@Test
	public void deletingAnUnknownUserIsA404() {
		when(repository.findById(99L)).thenReturn(Optional.empty());

		assertEquals(HttpStatus.NOT_FOUND, failure(() -> service.delete(99L, "root")).getStatus());
	}

	@Test
	public void changesThePasswordWhenTheCurrentOneIsRight() {
		AdminUser maria = user(2L, "maria", UserRole.USER, true, "old-password");
		when(repository.findByUsernameIgnoreCase("Maria")).thenReturn(Optional.of(maria));

		service.changePassword(new PasswordChangeRequestDto(" Maria ", "old-password", "new-password"));

		assertTrue(encoder.matches("new-password", maria.getPasswordHash()));
		assertFalse(encoder.matches("old-password", maria.getPasswordHash()));
		verify(repository).save(maria);
	}

	@Test
	public void aWrongPasswordAnUnknownUserAndADeactivatedUserAnswerTheSameError() {
		AdminUser maria = user(2L, "maria", UserRole.USER, true, "old-password");
		AdminUser off = user(3L, "off", UserRole.USER, false, "old-password");
		when(repository.findByUsernameIgnoreCase("maria")).thenReturn(Optional.of(maria));
		when(repository.findByUsernameIgnoreCase("off")).thenReturn(Optional.of(off));
		when(repository.findByUsernameIgnoreCase("nobody")).thenReturn(Optional.empty());

		ServicioException wrong = failure(
				() -> service.changePassword(new PasswordChangeRequestDto("maria", "bad-password", "new-password")));
		ServicioException unknown = failure(
				() -> service.changePassword(new PasswordChangeRequestDto("nobody", "old-password", "new-password")));
		ServicioException deactivated = failure(
				() -> service.changePassword(new PasswordChangeRequestDto("off", "old-password", "new-password")));

		for (ServicioException error : List.of(wrong, unknown, deactivated)) {
			assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
			assertEquals(Constants.INVALID_CREDENTIALS_MESSAGE, error.getMessage());
		}
		verify(repository, never()).save(any());
		assertTrue(encoder.matches("old-password", maria.getPasswordHash()));
	}

	@Test
	public void theNewPasswordMustDifferFromTheCurrentOne() {
		AdminUser maria = user(2L, "maria", UserRole.USER, true, "old-password");
		when(repository.findByUsernameIgnoreCase("maria")).thenReturn(Optional.of(maria));

		ServicioException error = failure(
				() -> service.changePassword(new PasswordChangeRequestDto("maria", "old-password", "old-password")));

		assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
		assertEquals(Constants.SAME_PASSWORD_MESSAGE, error.getMessage());
	}

	@Test
	public void givesTheNameAndRoleOfTheSignedInUser() {
		when(repository.findByUsernameIgnoreCase("maria"))
				.thenReturn(Optional.of(user(2L, "maria", UserRole.USER, true, "password-1")));

		CurrentUserDto current = service.current("maria");

		assertEquals("maria", current.username());
		assertEquals(UserRole.USER, current.role());
	}

	@Test
	public void lockstheUserNameAfterThreeWrongCurrentPasswordsAndRefusesEvenTheRightOne() {
		AdminUser maria = user(2L, "maria", UserRole.USER, true, "old-password");
		when(repository.findByUsernameIgnoreCase("maria")).thenReturn(Optional.of(maria));
		PasswordChangeRequestDto wrong = new PasswordChangeRequestDto("maria", "bad-password", "new-password");
		PasswordChangeRequestDto right = new PasswordChangeRequestDto("maria", "old-password", "new-password");

		for (int i = 0; i < 3; i++) {
			assertEquals(HttpStatus.UNAUTHORIZED, failure(() -> service.changePassword(wrong)).getStatus());
		}
		ServicioException locked = failure(() -> service.changePassword(right));

		assertEquals(HttpStatus.TOO_MANY_REQUESTS, locked.getStatus());
		assertEquals("Too many failed attempts. Try again in 15 minute(s)", locked.getMessage());
		assertTrue(encoder.matches("old-password", maria.getPasswordHash()));
	}

	@Test
	public void theUnknownUsersAreCountedToo() {
		when(repository.findByUsernameIgnoreCase("ghost")).thenReturn(Optional.empty());
		PasswordChangeRequestDto request = new PasswordChangeRequestDto("ghost", "bad-password", "new-password");

		for (int i = 0; i < 3; i++) {
			assertEquals(HttpStatus.UNAUTHORIZED, failure(() -> service.changePassword(request)).getStatus());
		}

		assertEquals(HttpStatus.TOO_MANY_REQUESTS, failure(() -> service.changePassword(request)).getStatus());
	}

	@Test
	public void aRightCurrentPasswordClearsTheCountOfWrongOnes() {
		AdminUser maria = user(2L, "maria", UserRole.USER, true, "old-password");
		when(repository.findByUsernameIgnoreCase("maria")).thenReturn(Optional.of(maria));

		failure(() -> service.changePassword(new PasswordChangeRequestDto("maria", "bad-password", "new-password")));
		failure(() -> service.changePassword(new PasswordChangeRequestDto("maria", "bad-password", "new-password")));
		service.changePassword(new PasswordChangeRequestDto("maria", "old-password", "new-password"));
		failure(() -> service.changePassword(new PasswordChangeRequestDto("maria", "bad-password", "other-password")));
		failure(() -> service.changePassword(new PasswordChangeRequestDto("maria", "bad-password", "other-password")));

		assertTrue(attempts.lockRemaining("maria").isEmpty());
	}

}
