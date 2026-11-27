package com.juniverse.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.juniverse.gateway.model.CorsRule;
import com.juniverse.gateway.repository.CorsRuleRepository;
import com.juniverse.gateway.util.Constants;

import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

/**
 * Tests for {@link CorsPolicyServiceImpl}.
 */
public class CorsPolicyServiceImplTest {

	private static CorsRule rule(String route, String origins, boolean credentials) {
		return CorsRule.builder().routeName(route).allowedOrigins(origins).allowedMethods("GET, POST")
				.allowedHeaders("Authorization").exposedHeaders("X-Correlation-Id").allowCredentials(credentials)
				.maxAgeSeconds(120).build();
	}

	private static CorsPolicyServiceImpl serviceOf(Flux<CorsRule> rules) {
		CorsRuleRepository repository = mock(CorsRuleRepository.class);
		when(repository.findAllByActiveTrue()).thenReturn(rules);
		return new CorsPolicyServiceImpl(repository);
	}

	@Test
	public void buildsTheMetadataSpringCloudGatewayReads() {
		StepVerifier.create(serviceOf(Flux.just(rule("a", "https://a.com, https://b.com", true))).findAll())
				.assertNext(policies -> {
					Map<String, Object> policy = policies.get("a");
					assertEquals(List.of("https://a.com", "https://b.com"), policy.get("allowedOrigins"));
					assertEquals(List.of("GET", "POST"), policy.get("allowedMethods"));
					assertEquals(List.of("Authorization"), policy.get("allowedHeaders"));
					assertEquals(List.of("X-Correlation-Id"), policy.get("exposedHeaders"));
					assertEquals(true, policy.get("allowCredentials"));
					assertEquals(120L, policy.get("maxAge"));
				}).verifyComplete();
	}

	@Test
	public void theRuleForEveryRouteUsesTheGlobalScope() {
		StepVerifier.create(serviceOf(Flux.just(rule(null, "https://all.com", false), rule(" ", "*", false)))
				.findAll())
				.assertNext(policies -> assertTrue(policies.containsKey(Constants.GLOBAL_SCOPE))).verifyComplete();
	}

	@Test
	public void neverAllowsCredentialsForEveryOrigin() {
		StepVerifier.create(serviceOf(Flux.just(rule("a", "*", true))).findAll())
				.assertNext(policies -> assertFalse((Boolean) policies.get("a").get("allowCredentials")))
				.verifyComplete();
	}

	@Test
	public void ignoresARuleWithoutOrigins() {
		StepVerifier.create(serviceOf(Flux.just(rule("a", " ", false))).findAll())
				.assertNext(policies -> assertTrue(policies.isEmpty())).verifyComplete();
	}

	@Test
	public void buildsRoutesWithoutPolicyWhenTheDatabaseFails() {
		StepVerifier.create(serviceOf(Flux.error(new IllegalStateException("db down"))).findAll())
				.assertNext(policies -> assertTrue(policies.isEmpty())).verifyComplete();
	}

	@Test
	public void convertsThePolicyIntoTheSpringConfigurationForTheOtherPatternsOfARoute() {
		Map<String, Object> policy = CorsPolicyServiceImpl.build(List.of(rule("a", "https://a.com", true))).get("a");

		org.springframework.web.cors.CorsConfiguration config = CorsPolicyServiceImpl.toConfiguration(policy);

		assertEquals(List.of("https://a.com"), config.getAllowedOrigins());
		assertEquals(List.of("GET", "POST"), config.getAllowedMethods());
		assertEquals(List.of("Authorization"), config.getAllowedHeaders());
		assertEquals(List.of("X-Correlation-Id"), config.getExposedHeaders());
		assertTrue(config.getAllowCredentials());
		assertEquals(120L, config.getMaxAge());
		assertEquals("https://a.com", config.checkOrigin("https://a.com"));
	}
}
