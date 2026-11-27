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

	private RouteSecurityConfigServiceImpl newService() {
		return new RouteSecurityConfigServiceImpl(repository, AuthMode.NONE, 60);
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

}
