package com.juniverse.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import com.juniverse.gateway.dto.RateLimitConfigDto;
import com.juniverse.gateway.dto.RateLimitResultDto;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * Unit tests for {@link RedisRateLimiterServiceImpl}.
 */
public class RedisRateLimiterServiceImplTest {

	private static final RateLimitConfigDto CONFIG = new RateLimitConfigDto(5, 10);

	private static final RateLimitConfigDto IDENTITY_CONFIG = new RateLimitConfigDto(50, 100);

	private ReactiveStringRedisTemplate redisTemplate;

	private RedisRateLimiterServiceImpl service;

	@BeforeEach
	public void setUp() {
		redisTemplate = mock(ReactiveStringRedisTemplate.class);
		RateLimitConfigService configService = mock(RateLimitConfigService.class);
		when(configService.findByRoute("route")).thenReturn(Mono.just(CONFIG));
		when(configService.findIdentityByRoute("route")).thenReturn(Mono.just(IDENTITY_CONFIG));
		when(configService.findIdentityByRoute("plain")).thenReturn(Mono.empty());
		service = new RedisRateLimiterServiceImpl(redisTemplate, configService);
	}

	@Test
	public void luaScriptIsOnTheClasspath() {
		org.junit.jupiter.api.Assertions.assertTrue(
				new org.springframework.core.io.ClassPathResource(com.juniverse.gateway.util.Constants.RATE_LIMIT_SCRIPT_PATH)
						.exists());
	}

	@Test
	public void allowsWhenScriptReturnsOne() {
		doReturn(Flux.just(List.of(1L, 9L))).when(redisTemplate).execute(any(RedisScript.class), anyList(),
				anyList());

		StepVerifier.create(service.consume("route", "10.0.0.1")).assertNext(result -> {
			assertTrue(result.allowed());
			assertEquals(9L, result.remainingTokens());
			assertEquals(CONFIG, result.config());
		}).verifyComplete();
	}

	@Test
	public void rejectsWhenScriptReturnsZero() {
		doReturn(Flux.just(List.of(0L, 0L))).when(redisTemplate).execute(any(RedisScript.class), anyList(),
				anyList());

		StepVerifier.create(service.consume("route", "10.0.0.1"))
				.assertNext(result -> assertFalse(result.allowed())).verifyComplete();
	}

	@Test
	public void allowsWhenRedisFails() {
		doReturn(Flux.error(new IllegalStateException("redis down"))).when(redisTemplate)
				.execute(any(RedisScript.class), anyList(), anyList());

		Mono<RateLimitResultDto> result = service.consume("route", "10.0.0.1");

		StepVerifier.create(result).assertNext(r -> {
			assertTrue(r.allowed());
			assertEquals(-1L, r.remainingTokens());
		}).verifyComplete();
	}


	@Test
	public void identityBucketUsesTheIdentityConfigAndItsOwnKey() {
		doReturn(Flux.just(List.of(1L, 99L))).when(redisTemplate).execute(any(RedisScript.class), anyList(),
				anyList());

		StepVerifier.create(service.consumeIdentity("route", "key:abc")).assertNext(result -> {
			assertTrue(result.allowed());
			assertEquals(IDENTITY_CONFIG, result.config());
		}).verifyComplete();

		org.mockito.ArgumentCaptor<List<String>> keys = org.mockito.ArgumentCaptor.forClass(List.class);
		org.mockito.Mockito.verify(redisTemplate).execute(any(RedisScript.class), keys.capture(), anyList());
		assertTrue(keys.getValue().get(0).contains("{route:identity:key:abc}"));
	}

	@Test
	public void routeWithoutIdentityLimitConsumesNothing() {
		StepVerifier.create(service.consumeIdentity("plain", "key:abc")).verifyComplete();

		org.mockito.Mockito.verifyNoInteractions(redisTemplate);
	}

	@Test
	public void identityBucketAllowsWhenRedisFails() {
		doReturn(Flux.error(new IllegalStateException("redis down"))).when(redisTemplate)
				.execute(any(RedisScript.class), anyList(), anyList());

		StepVerifier.create(service.consumeIdentity("route", "key:abc"))
				.assertNext(result -> assertTrue(result.allowed())).verifyComplete();
	}

	@Test
	@SuppressWarnings("unchecked")
	public void aScopeWithItsOwnLimitUsesThatLimitAndItsOwnBucket() {
		doReturn(Flux.just(List.of(1L, 3L))).when(redisTemplate).execute(any(RedisScript.class), anyList(), anyList());
		RateLimitConfigDto own = new RateLimitConfigDto(100, 300);

		StepVerifier.create(service.consume("route/abc123", "10.0.0.1", own)).assertNext(result -> {
			assertTrue(result.allowed());
			assertEquals(own, result.config());
		}).verifyComplete();
		StepVerifier.create(service.consumeIdentity("route/abc123", "key:k1", own))
				.assertNext(result -> assertEquals(own, result.config())).verifyComplete();

		org.mockito.ArgumentCaptor<List<String>> keys = org.mockito.ArgumentCaptor.forClass(List.class);
		org.mockito.ArgumentCaptor<List<String>> args = org.mockito.ArgumentCaptor.forClass(List.class);
		org.mockito.Mockito.verify(redisTemplate, org.mockito.Mockito.times(2)).execute(any(RedisScript.class), keys.capture(),
				args.capture());
		assertTrue(keys.getAllValues().get(0).get(0).contains("{route/abc123:10.0.0.1}"));
		assertTrue(keys.getAllValues().get(1).get(0).contains("{route/abc123:identity:key:k1}"));
		assertEquals("100", args.getAllValues().get(0).get(0));
		assertEquals("300", args.getAllValues().get(0).get(1));
	}
}
