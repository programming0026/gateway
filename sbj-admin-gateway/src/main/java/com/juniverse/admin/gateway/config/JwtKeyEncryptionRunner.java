package com.juniverse.admin.gateway.config;

import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.juniverse.admin.gateway.model.RouteSecurity;
import com.juniverse.admin.gateway.repository.RouteSecurityRepository;
import com.juniverse.admin.gateway.service.SecretCipher;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Encrypts, when the application starts, the JWT keys that were saved in plain text before the encryption
 * existed. It does nothing once every key is encrypted, so it is safe to run on every start.
 *
 * @author Java Universe
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtKeyEncryptionRunner implements ApplicationRunner {

	/** The route security repository. */
	private final RouteSecurityRepository routeSecurityRepository;

	/** The cipher. */
	private final SecretCipher secretCipher;

	/**
	 * Encrypts the plain text keys.
	 *
	 * @param args the arguments
	 */
	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		List<RouteSecurity> plain = routeSecurityRepository.findAll().stream()
				.filter(security -> StringUtils.hasText(security.getJwtKey())
						&& !secretCipher.isEncrypted(security.getJwtKey()))
				.toList();
		for (RouteSecurity security : plain) {
			security.setJwtKey(secretCipher.encrypt(security.getJwtKey()));
			routeSecurityRepository.save(security);
		}
		if (!plain.isEmpty()) {
			log.info("Encrypted the JWT key of {} route(s) that was stored in plain text", plain.size());
		}
	}

}
