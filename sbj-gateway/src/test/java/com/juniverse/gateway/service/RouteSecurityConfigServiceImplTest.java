package com.juniverse.gateway.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.juniverse.gateway.dto.RouteSecurityConfigDto;
import com.juniverse.gateway.enums.AuthMode;
import com.juniverse.gateway.enums.JwtAlgorithm;
import com.juniverse.gateway.model.RouteSecurity;
import com.juniverse.gateway.repository.RouteSecurityRepository;

import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

/**
 * Unit tests for {@link RouteSecurityConfigServiceImpl}.
 */
public class RouteSecurityConfigServiceImplTest {

	private final RouteSecurityRepository repository = mock(RouteSecurityRepository.class);

	private final SecretCipher cipher = new AesGcmSecretCipher("the-password-of-the-keys");

	private RouteSecurityConfigServiceImpl newService() {
		return new RouteSecurityConfigServiceImpl(repository, cipher, AuthMode.NONE, 60);
	}

	@Test
	public void returnsTheConfigurationOfTheRoute() {
		when(repository.findAllByActiveTrue()).thenReturn(Flux.just(RouteSecurity.builder().routeName("a")
				.authMode(AuthMode.JWT).jwtAlgorithm(JwtAlgorithm.HS256).jwtKey("k").build()));

		StepVerifier.create(newService().findByRoute("a"))
				.expectNext(new RouteSecurityConfigDto(AuthMode.JWT, JwtAlgorithm.HS256, "k")).verifyComplete();
	}

	@Test
	public void returnsTheDefaultModeWhenRouteHasNoConfiguration() {
		when(repository.findAllByActiveTrue()).thenReturn(Flux.empty());

		StepVerifier.create(newService().findByRoute("unknown"))
				.expectNext(new RouteSecurityConfigDto(AuthMode.NONE, null, null)).verifyComplete();
	}

	@Test
	public void ignoresRowsWithoutMode() {
		when(repository.findAllByActiveTrue()).thenReturn(Flux.just(RouteSecurity.builder().routeName("a").build()));

		StepVerifier.create(newService().findByRoute("a"))
				.expectNext(new RouteSecurityConfigDto(AuthMode.NONE, null, null)).verifyComplete();
	}

	@Test
	public void propagatesDatabaseErrors() {
		when(repository.findAllByActiveTrue()).thenReturn(Flux.error(new IllegalStateException("db down")));

		StepVerifier.create(newService().findByRoute("a")).expectError(IllegalStateException.class).verify();
	}


	@Test
	public void decryptsTheStoredKeyAndAlsoAcceptsOneSavedInPlainText() {
		String secret = "0123456789-0123456789-0123456789-ab";
		when(repository.findAllByActiveTrue()).thenReturn(Flux.just(
				RouteSecurity.builder().routeName("encrypted").authMode(AuthMode.JWT).jwtAlgorithm(JwtAlgorithm.HS256)
						.jwtKey(cipher.encrypt(secret)).build(),
				RouteSecurity.builder().routeName("old").authMode(AuthMode.JWT).jwtAlgorithm(JwtAlgorithm.HS256)
						.jwtKey(secret).build()));
		RouteSecurityConfigServiceImpl service = newService();

		StepVerifier.create(service.findByRoute("encrypted"))
				.expectNext(new RouteSecurityConfigDto(AuthMode.JWT, JwtAlgorithm.HS256, secret)).verifyComplete();
		StepVerifier.create(service.findByRoute("old"))
				.expectNext(new RouteSecurityConfigDto(AuthMode.JWT, JwtAlgorithm.HS256, secret)).verifyComplete();
	}

	@Test
	public void aKeyThatCannotBeDecryptedLeavesThatRouteWithoutKeyAndTheOthersWorking() {
		String encryptedWithAnotherPassword = new AesGcmSecretCipher("another-password").encrypt("x".repeat(40));
		when(repository.findAllByActiveTrue()).thenReturn(Flux.just(
				RouteSecurity.builder().routeName("broken").authMode(AuthMode.JWT).jwtAlgorithm(JwtAlgorithm.HS256)
						.jwtKey(encryptedWithAnotherPassword).build(),
				RouteSecurity.builder().routeName("fine").authMode(AuthMode.API_KEY).build()));
		RouteSecurityConfigServiceImpl service = newService();

		// No key: the validator rejects every token of that route (fail closed), the secret is not exposed
		StepVerifier.create(service.findByRoute("broken"))
				.expectNext(new RouteSecurityConfigDto(AuthMode.JWT, JwtAlgorithm.HS256, null)).verifyComplete();
		StepVerifier.create(service.findByRoute("fine"))
				.expectNext(new RouteSecurityConfigDto(AuthMode.API_KEY, null, null)).verifyComplete();
	}

}
