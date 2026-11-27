package com.juniverse.admin.gateway.service;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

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
import com.juniverse.admin.gateway.util.PageUtils;
import com.juniverse.admin.gateway.util.TimeUtils;

/**
 * Default {@link UserService}.
 *
 * @author Java Universe
 */
@Service
public class UserServiceImpl implements UserService {

	/** The user repository. */
	private final AdminUserRepository userRepository;

	/** The password encoder. */
	private final PasswordEncoder passwordEncoder;

	/** The failed sign in attempts, shared with the HTTP Basic sign in. */
	private final LoginAttemptService loginAttemptService;

	/**
	 * Hash compared when the user does not exist, so that a wrong user name and a wrong password take the
	 * same time and cannot be told apart.
	 */
	private final String unknownUserHash;

	/**
	 * Creates the service.
	 *
	 * @param userRepository  the user repository
	 * @param passwordEncoder the password encoder
	 * @param loginAttemptService the failed sign in attempts
	 */
	public UserServiceImpl(AdminUserRepository userRepository, PasswordEncoder passwordEncoder,
			LoginAttemptService loginAttemptService) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.loginAttemptService = loginAttemptService;
		this.unknownUserHash = passwordEncoder.encode(UUID.randomUUID().toString());
	}

	/**
	 * Finds a page of users.
	 *
	 * @param page the zero based page number
	 * @param size the page size
	 * @return the page
	 */
	@Override
	@Transactional(readOnly = true)
	public PageDto<UserDto> findAll(int page, int size) {
		return PageUtils.toDto(userRepository.findAll(PageUtils.pageable(page, size)), this::toDto);
	}

	/**
	 * Finds a user.
	 *
	 * @param id the id
	 * @return the user
	 */
	@Override
	@Transactional(readOnly = true)
	public UserDto findById(Long id) {
		return toDto(find(id));
	}

	/**
	 * Creates a user.
	 *
	 * @param request the data of the user
	 * @return the created user
	 */
	@Override
	@Transactional
	public UserDto create(UserRequestDto request) {
		String username = request.username().trim();
		if (!StringUtils.hasText(request.password())) {
			throw ServicioException.badRequest(Constants.PASSWORD_REQUIRED_MESSAGE);
		}
		if (userRepository.existsByUsernameIgnoreCase(username)) {
			throw ServicioException.conflict(Constants.USERNAME_TAKEN_MESSAGE);
		}
		AdminUser user = new AdminUser();
		user.setUsername(username);
		user.setPasswordHash(passwordEncoder.encode(request.password()));
		user.setRole(request.role());
		user.setActive(request.active() == null || request.active());
		return toDto(userRepository.save(user));
	}

	/**
	 * Updates a user.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @param actor   the user who makes the change
	 * @return the updated user
	 */
	@Override
	@Transactional
	public UserDto update(Long id, UserRequestDto request, String actor) {
		AdminUser user = find(id);
		boolean active = request.active() == null ? user.isActive() : request.active();
		if (isSame(user, actor) && !active) {
			throw ServicioException.conflict(Constants.OWN_USER_MESSAGE);
		}
		if (isActiveAdmin(user) && (request.role() != UserRole.ADMIN || !active)) {
			requireAnotherAdmin();
		}
		user.setRole(request.role());
		user.setActive(active);
		if (StringUtils.hasText(request.password())) {
			user.setPasswordHash(passwordEncoder.encode(request.password()));
		}
		return toDto(userRepository.save(user));
	}

	/**
	 * Deletes a user.
	 *
	 * @param id    the id
	 * @param actor the user who makes the change
	 */
	@Override
	@Transactional
	public void delete(Long id, String actor) {
		AdminUser user = find(id);
		if (isSame(user, actor)) {
			throw ServicioException.conflict(Constants.OWN_USER_MESSAGE);
		}
		if (isActiveAdmin(user)) {
			requireAnotherAdmin();
		}
		userRepository.delete(user);
	}

	/**
	 * Changes the password of a user after checking the current one.
	 *
	 * @param request the sign in name, the current password and the new password
	 */
	@Override
	@Transactional
	public void changePassword(PasswordChangeRequestDto request) {
		String username = request.username().trim();
		loginAttemptService.lockRemaining(username).ifPresent(left -> {
			throw new ServicioException(String.format(Constants.LOCKED_MESSAGE_FORMAT, minutes(left)),
					HttpStatus.TOO_MANY_REQUESTS);
		});
		AdminUser user = userRepository.findByUsernameIgnoreCase(username).orElse(null);
		String hash = user == null ? unknownUserHash : user.getPasswordHash();
		boolean matches = passwordEncoder.matches(request.currentPassword(), hash);
		if (user == null || !user.isActive() || !matches) {
			loginAttemptService.recordFailure(username);
			throw new ServicioException(Constants.INVALID_CREDENTIALS_MESSAGE, HttpStatus.UNAUTHORIZED);
		}
		loginAttemptService.reset(username);
		if (request.currentPassword().equals(request.newPassword())) {
			throw ServicioException.badRequest(Constants.SAME_PASSWORD_MESSAGE);
		}
		user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
		userRepository.save(user);
	}

	/**
	 * Gives the data of a signed in user.
	 *
	 * @param username the sign in name
	 * @return the user
	 */
	@Override
	@Transactional(readOnly = true)
	public CurrentUserDto current(String username) {
		AdminUser user = userRepository.findByUsernameIgnoreCase(username)
				.orElseThrow(() -> new ServicioException(Constants.INVALID_CREDENTIALS_MESSAGE, HttpStatus.UNAUTHORIZED));
		return new CurrentUserDto(user.getUsername(), user.getRole());
	}

	/**
	 * Rounds a time up to whole minutes, for the message.
	 *
	 * @param duration the time
	 * @return the minutes, at least 1
	 */
	private static long minutes(java.time.Duration duration) {
		return Math.max(1, (duration.toSeconds() + 59) / 60);
	}

	/**
	 * Finds a user or fails with a 404.
	 *
	 * @param id the id
	 * @return the user
	 */
	private AdminUser find(Long id) {
		return userRepository.findById(id).orElseThrow(() -> ServicioException.notFound(Constants.USER_LABEL, id));
	}

	/**
	 * Whether the user is the one who makes the change.
	 *
	 * @param user  the user
	 * @param actor the sign in name of the one who makes the change
	 * @return {@code true} if they are the same
	 */
	private static boolean isSame(AdminUser user, String actor) {
		return actor != null && user.getUsername().equalsIgnoreCase(actor);
	}

	/**
	 * Whether the user is an administrator who can sign in.
	 *
	 * @param user the user
	 * @return {@code true} if it is an active administrator
	 */
	private static boolean isActiveAdmin(AdminUser user) {
		return user.isActive() && user.getRole() == UserRole.ADMIN;
	}

	/**
	 * Fails unless there is another active administrator besides the one being changed.
	 */
	private void requireAnotherAdmin() {
		if (userRepository.countByRoleAndActiveTrue(UserRole.ADMIN) <= 1) {
			throw ServicioException.conflict(Constants.LAST_ADMIN_MESSAGE);
		}
	}

	/**
	 * Maps a user to its DTO (without the password).
	 *
	 * @param user the user
	 * @return the DTO
	 */
	private UserDto toDto(AdminUser user) {
		return new UserDto(user.getId(), user.getUsername(), user.getRole(), user.isActive(),
				TimeUtils.toInstant(user.getCreationDatetime()), TimeUtils.toInstant(user.getModificationDatetime()));
	}

}
