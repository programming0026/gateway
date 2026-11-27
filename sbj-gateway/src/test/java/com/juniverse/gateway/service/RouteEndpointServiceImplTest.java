package com.juniverse.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.juniverse.gateway.model.RouteEndpoint;
import com.juniverse.gateway.repository.RouteEndpointRepository;

import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

/**
 * Tests for {@link RouteEndpointServiceImpl}.
 */
public class RouteEndpointServiceImplTest {

	private static RouteEndpoint endpoint(String route, String path) {
		return RouteEndpoint.builder().routeName(route).path(path).enabled(true).position(0).build();
	}

	@Test
	public void groupsTheEndpointsByRouteKeepingTheirOrder() {
		RouteEndpointRepository repository = mock(RouteEndpointRepository.class);
		when(repository.findAllByOrderByPositionAscIdAsc()).thenReturn(
				Flux.just(endpoint("a", "/one"), endpoint("b", "/x"), endpoint("a", "/two")));

		StepVerifier.create(new RouteEndpointServiceImpl(repository).findAll()).assertNext(byRoute -> {
			assertEquals(List.of("/one", "/two"), byRoute.get("a").stream().map(RouteEndpoint::getPath).toList());
			assertEquals(List.of("/x"), byRoute.get("b").stream().map(RouteEndpoint::getPath).toList());
			assertTrue(!byRoute.containsKey("c"));
		}).verifyComplete();
	}

	@Test
	public void noEndpointsIsAnEmptyMap() {
		RouteEndpointRepository repository = mock(RouteEndpointRepository.class);
		when(repository.findAllByOrderByPositionAscIdAsc()).thenReturn(Flux.empty());

		StepVerifier.create(new RouteEndpointServiceImpl(repository).findAll())
				.assertNext(byRoute -> assertTrue(byRoute.isEmpty())).verifyComplete();
	}

	@Test
	public void aFailureIsNotHiddenSoTheRoutesAreNotBuiltWithAWrongExposure() {
		RouteEndpointRepository repository = mock(RouteEndpointRepository.class);
		when(repository.findAllByOrderByPositionAscIdAsc()).thenReturn(Flux.error(new IllegalStateException("db down")));

		StepVerifier.create(new RouteEndpointServiceImpl(repository).findAll()).expectError(IllegalStateException.class)
				.verify();
	}
}
