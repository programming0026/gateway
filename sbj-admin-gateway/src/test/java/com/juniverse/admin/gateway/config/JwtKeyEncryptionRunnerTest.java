package com.juniverse.admin.gateway.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

import com.juniverse.admin.gateway.model.RouteSecurity;
import com.juniverse.admin.gateway.repository.RouteSecurityRepository;
import com.juniverse.admin.gateway.service.AesGcmSecretCipher;
import com.juniverse.admin.gateway.service.SecretCipher;

/**
 * Unit tests for {@link JwtKeyEncryptionRunner}.
 */
public class JwtKeyEncryptionRunnerTest {

	private final SecretCipher cipher = new AesGcmSecretCipher("the-password-of-the-keys");

	private final RouteSecurityRepository repository = mock(RouteSecurityRepository.class);

	private static RouteSecurity security(String routeName, String key) {
		RouteSecurity security = new RouteSecurity();
		security.setRouteName(routeName);
		security.setJwtKey(key);
		return security;
	}

	@Test
	public void encryptsTheKeysSavedInPlainTextAndLeavesTheRestAlone() {
		RouteSecurity plain = security("a", "0123456789-0123456789-0123456789-ab");
		RouteSecurity already = security("b", cipher.encrypt("another-0123456789-0123456789-secret"));
		String alreadyBefore = already.getJwtKey();
		RouteSecurity none = security("c", null);
		RouteSecurity blank = security("d", "  ");
		when(repository.findAll()).thenReturn(List.of(plain, already, none, blank));

		new JwtKeyEncryptionRunner(repository, cipher).run(new DefaultApplicationArguments());

		assertTrue(cipher.isEncrypted(plain.getJwtKey()));
		assertEquals("0123456789-0123456789-0123456789-ab", cipher.decrypt(plain.getJwtKey()));
		assertEquals(alreadyBefore, already.getJwtKey());
		assertEquals(null, none.getJwtKey());
		verify(repository).save(plain);
		verify(repository, never()).save(already);
		verify(repository, never()).save(none);
		verify(repository, never()).save(blank);
	}

	@Test
	public void doesNothingWhenEveryKeyIsEncrypted() {
		when(repository.findAll()).thenReturn(List.of(security("a", cipher.encrypt("x".repeat(40)))));

		new JwtKeyEncryptionRunner(repository, cipher).run(new DefaultApplicationArguments());

		verify(repository, never()).save(any());
	}

}
