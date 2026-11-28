package com.juniverse.admin.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import com.juniverse.admin.gateway.dto.RouteSecurityDto;
import com.juniverse.admin.gateway.dto.RouteSecurityRequestDto;
import com.juniverse.admin.gateway.enums.AuthMode;
import com.juniverse.admin.gateway.enums.JwtAlgorithm;
import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.model.RouteSecurity;
import com.juniverse.admin.gateway.repository.RouteSecurityRepository;
import com.juniverse.admin.gateway.util.Constants;

/**
 * Unit tests for {@link RouteSecurityServiceImpl}.
 */
public class RouteSecurityServiceImplTest {

	private static final String SECRET = "0123456789-0123456789-0123456789-ab";

	private RouteSecurityRepository repository;

	private RouteReferenceService routeReferenceService;

	private RouteSecurityServiceImpl service;

	private SecretCipher cipher;

	@BeforeEach
	public void setUp() {
		repository = mock(RouteSecurityRepository.class);
		routeReferenceService = mock(RouteReferenceService.class);
		cipher = new AesGcmSecretCipher("test-password-of-the-keys");
		service = new RouteSecurityServiceImpl(repository, routeReferenceService, cipher);
		when(repository.save(any(RouteSecurity.class))).thenAnswer(invocation -> {
			RouteSecurity security = invocation.getArgument(0);
			if (security.getId() == null) {
				security.setId(5L);
			}
			return security;
		});
	}

	private static RouteSecurityRequestDto request(AuthMode mode, JwtAlgorithm algorithm, String key) {
		return new RouteSecurityRequestDto("a", mode, algorithm, key, null);
	}

	private static RouteSecurity stored(JwtAlgorithm algorithm, String key) {
		RouteSecurity security = new RouteSecurity();
		security.setId(5L);
		security.setRouteName("a");
		security.setAuthMode(AuthMode.JWT);
		security.setJwtAlgorithm(algorithm);
		security.setJwtKey(key);
		return security;
	}

	private void assertBadRequest(Runnable action, String message) {
		ServicioException ex = assertThrows(ServicioException.class, action::run);
		assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
		assertEquals(message, ex.getMessage());
	}

	@Test
	public void apiKeyModeStoresNoJwtSettings() {
		RouteSecurityDto created = service.create(request(AuthMode.API_KEY, JwtAlgorithm.HS256, SECRET));

		assertEquals(AuthMode.API_KEY, created.authMode());
		assertNull(created.jwtAlgorithm());
		assertFalse(created.jwtKeyConfigured());
		verify(routeReferenceService).requireExistingRoute("a");
	}

	@Test
	public void jwtModeStoresAValidSecretWithoutReturningIt() {
		RouteSecurityDto created = service.create(request(AuthMode.JWT, JwtAlgorithm.HS256, SECRET));

		assertEquals(JwtAlgorithm.HS256, created.jwtAlgorithm());
		assertTrue(created.jwtKeyConfigured());
		assertTrue(created.toString().indexOf(SECRET) < 0);
	}

	@Test
	public void jwtModeStoresAValidRsaPublicKey() throws Exception {
		KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
		generator.initialize(2048);
		String pem = Base64.getEncoder().encodeToString(generator.generateKeyPair().getPublic().getEncoded());

		RouteSecurityDto created = service.create(request(AuthMode.API_KEY_OR_JWT, JwtAlgorithm.RS256, pem));

		assertEquals(JwtAlgorithm.RS256, created.jwtAlgorithm());
		assertTrue(created.jwtKeyConfigured());
	}

	@Test
	public void jwtModeRequiresAnAlgorithmAndAKey() {
		assertBadRequest(() -> service.create(request(AuthMode.JWT, null, SECRET)),
				Constants.JWT_SETTINGS_REQUIRED_MESSAGE);
		assertBadRequest(() -> service.create(request(AuthMode.JWT, JwtAlgorithm.HS256, null)),
				Constants.JWT_SETTINGS_REQUIRED_MESSAGE);
		assertBadRequest(() -> service.create(request(AuthMode.JWT, JwtAlgorithm.HS256, "   ")),
				Constants.JWT_SETTINGS_REQUIRED_MESSAGE);
		verify(repository, never()).save(any());
	}

	@Test
	public void jwtModeRejectsAnInvalidKey() {
		assertBadRequest(() -> service.create(request(AuthMode.JWT, JwtAlgorithm.HS256, "short")),
				Constants.JWT_HS256_KEY_INVALID_MESSAGE);
		// A secret made up for RS256 gets the message that explains what RS256 needs, not the HS256 one
		assertBadRequest(() -> service.create(request(AuthMode.JWT, JwtAlgorithm.RS256, "not a key")),
				Constants.JWT_RS256_KEY_INVALID_MESSAGE);
		assertBadRequest(() -> service.create(request(AuthMode.JWT, JwtAlgorithm.RS256, SECRET)),
				Constants.JWT_RS256_KEY_INVALID_MESSAGE);
	}

	@Test
	public void rejectsASecondConfigurationForTheSameRoute() {
		when(repository.existsByRouteName("a")).thenReturn(true);

		ServicioException ex = assertThrows(ServicioException.class,
				() -> service.create(request(AuthMode.API_KEY, null, null)));

		assertEquals(HttpStatus.CONFLICT, ex.getStatus());
	}

	@Test
	public void updateKeepsTheStoredKeyWhenNoneIsSentAndTheAlgorithmIsTheSame() {
		RouteSecurity security = stored(JwtAlgorithm.HS256, SECRET);
		when(repository.findById(5L)).thenReturn(Optional.of(security));

		RouteSecurityDto updated = service.update(5L, request(AuthMode.JWT, JwtAlgorithm.HS256, null));

		assertTrue(updated.jwtKeyConfigured());
		assertEquals(SECRET, security.getJwtKey());
	}

	@Test
	public void updateReplacesTheKeyWhenOneIsSent() {
		RouteSecurity security = stored(JwtAlgorithm.HS256, SECRET);
		when(repository.findById(5L)).thenReturn(Optional.of(security));
		String newSecret = "another-secret-another-secret-another";

		service.update(5L, request(AuthMode.JWT, JwtAlgorithm.HS256, newSecret));

		assertTrue(cipher.isEncrypted(security.getJwtKey()));
		assertEquals(newSecret, cipher.decrypt(security.getJwtKey()));
	}

	@Test
	public void updateRequiresANewKeyWhenTheAlgorithmChanges() {
		when(repository.findById(5L)).thenReturn(Optional.of(stored(JwtAlgorithm.HS256, SECRET)));

		assertBadRequest(() -> service.update(5L, request(AuthMode.JWT, JwtAlgorithm.RS256, null)),
				Constants.JWT_SETTINGS_REQUIRED_MESSAGE);
	}

	@Test
	public void switchingToApiKeyModeClearsTheStoredKey() {
		RouteSecurity security = stored(JwtAlgorithm.HS256, SECRET);
		when(repository.findById(5L)).thenReturn(Optional.of(security));

		RouteSecurityDto updated = service.update(5L, request(AuthMode.API_KEY, null, null));

		assertNull(security.getJwtKey());
		assertNull(security.getJwtAlgorithm());
		assertFalse(updated.jwtKeyConfigured());
	}

	@Test
	public void movingAConfigurationToAnotherRouteChecksTheRoute() {
		when(repository.findById(5L)).thenReturn(Optional.of(stored(null, null)));
		when(repository.existsByRouteNameAndIdNot("b", 5L)).thenReturn(true);

		ServicioException ex = assertThrows(ServicioException.class,
				() -> service.update(5L, new RouteSecurityRequestDto("b", AuthMode.API_KEY, null, null, null)));

		assertEquals(HttpStatus.CONFLICT, ex.getStatus());
		verify(routeReferenceService).requireExistingRoute("b");
	}

	@Test
	public void missingConfigurationIsA404() {
		when(repository.findById(99L)).thenReturn(Optional.empty());

		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServicioException.class, () -> service.findById(99L)).getStatus());
	}


	@Test
	public void theKeyIsStoredEncryptedNeverInPlainText() {
		service.create(request(AuthMode.JWT, JwtAlgorithm.HS256, SECRET));

		ArgumentCaptor<RouteSecurity> captor = ArgumentCaptor.forClass(RouteSecurity.class);
		verify(repository).save(captor.capture());
		String stored = captor.getValue().getJwtKey();
		assertTrue(stored.startsWith("enc:v1:"));
		assertFalse(stored.contains(SECRET));
		assertEquals(SECRET, cipher.decrypt(stored));
	}

	@Test
	public void theStoredKeyIsKeptAsItIsWhenTheRequestHasNone() {
		RouteSecurity existing = new RouteSecurity();
		existing.setId(5L);
		existing.setRouteName("a");
		existing.setAuthMode(AuthMode.JWT);
		existing.setJwtAlgorithm(JwtAlgorithm.HS256);
		String encrypted = cipher.encrypt(SECRET);
		existing.setJwtKey(encrypted);
		when(repository.findById(5L)).thenReturn(Optional.of(existing));

		RouteSecurityDto updated = service.update(5L, request(AuthMode.JWT, JwtAlgorithm.HS256, null));

		assertEquals(encrypted, existing.getJwtKey());
		assertTrue(updated.jwtKeyConfigured());
	}

}
