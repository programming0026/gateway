package com.juniverse.admin.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.juniverse.admin.gateway.enums.UserRole;
import com.juniverse.admin.gateway.model.AdminUser;
import com.juniverse.admin.gateway.repository.AdminUserRepository;
import com.juniverse.admin.gateway.util.Constants;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Creates the first administrator when the application starts and there are no users, from
 * {@code admin.security.username} and {@code admin.security.password}. Once there are users these
 * settings are ignored: the passwords live in the database and are changed from the console.
 *
 * @author Java Universe
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AdminUserBootstrapRunner implements ApplicationRunner {

	/** The user repository. */
	private final AdminUserRepository userRepository;

	/** The password encoder. */
	private final PasswordEncoder passwordEncoder;

	/** The user name of the first administrator. */
	@Value("${admin.security.username:}")
	private String username;

	/** The password of the first administrator. */
	@Value("${admin.security.password:}")
	private String password;

	/**
	 * Creates the first administrator if there are no users.
	 *
	 * @param args the arguments
	 */
	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		if (userRepository.count() > 0) {
			return;
		}
		if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
			throw new IllegalStateException(Constants.ADMIN_NOT_CONFIGURED_MESSAGE);
		}
		AdminUser admin = new AdminUser();
		admin.setUsername(username.trim());
		admin.setPasswordHash(passwordEncoder.encode(password));
		admin.setRole(UserRole.ADMIN);
		admin.setActive(true);
		userRepository.save(admin);
		log.info("Created the first administrator '{}'", admin.getUsername());
	}

}
