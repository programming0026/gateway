package com.juniverse.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import com.juniverse.gateway.dto.QuotaConfigDto;
import com.juniverse.gateway.dto.QuotaResultDto;
import com.juniverse.gateway.util.Constants;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * Unit tests for {@link RedisQuotaServiceImpl}.
 */
public class RedisQuotaServiceImplTest {

	/** 2026-03-15 10:00:00 UTC. */
	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-03-15T10:00:00Z"), ZoneOffset.UTC);

	private ReactiveStringRedisTemplate redisTemplate;

	private RedisQuotaServiceImpl service;

	@BeforeEach
	public void setUp() {
		redisTemplate = mock(ReactiveStringRedisTemplate.class);
		RateLimitConfigService configService = mock(RateLimitConfigService.class);
		when(configService.findQuotaByRoute("route")).thenReturn(Mono.just(new QuotaConfigDto(100L, 3000L)));
		when(configService.findQuotaByRoute("plain")).thenReturn(Mono.empty());
		service = new RedisQuotaServiceImpl(redisTemplate, configService, CLOCK);
	}

	@Test
	public void luaScriptIsOnTheClasspath() {
		assertTrue(new org.springframework.core.io.ClassPathResource(Constants.QUOTA_SCRIPT_PATH).exists());
	}

	@Test
	@SuppressWarnings("unchecked")
	public void usesOneCounterPerDayAndMonthOfTheCallerAndSendsTheQuotas() {
		doReturn(Flux.just(List.of(1L, 7L, 70L))).when(redisTemplate).execute(any(RedisScript.class), anyList(),
				anyList());

		StepVerifier.create(service.consume("route", "key:abc")).assertNext(result -> {
			assertTrue(result.allowed());
			assertEquals(93L, result.remainingDaily());
			assertEquals(2930L, result.remainingMonthly());
			assertEquals(0L, result.retryAfterSeconds());
		}).verifyComplete();

		ArgumentCaptor<List<String>> keys = ArgumentCaptor.forClass(List.class);
		ArgumentCaptor<List<String>> args = ArgumentCaptor.forClass(List.class);
		verify(redisTemplate).execute(any(RedisScript.class), keys.capture(), args.capture());
		assertEquals("gateway_quota.{route:key:abc}.day.20260315", keys.getValue().get(0));
		assertEquals("gateway_quota.{route:key:abc}.month.202603", keys.getValue().get(1));
		assertEquals("100", args.getValue().get(0));
		assertEquals("3000", args.getValue().get(1));
	}

	@Test
	@SuppressWarnings("unchecked")
	public void aRouteWithoutQuotaConsumesNothing() {
		StepVerifier.create(service.consume("plain", "key:abc")).verifyComplete();

		verifyNoInteractions(redisTemplate);
	}

	@Test
	@SuppressWarnings("unchecked")
	public void allowsWhenRedisFails() {
		doReturn(Flux.error(new IllegalStateException("redis down"))).when(redisTemplate)
				.execute(any(RedisScript.class), anyList(), anyList());

		StepVerifier.create(service.consume("route", "key:abc")).assertNext(result -> {
			assertTrue(result.allowed());
			assertEquals(-1L, result.remainingDaily());
		}).verifyComplete();
	}

	@Test
	public void aUsedUpDailyQuotaStartsAgainAtMidnightUtc() {
		ZonedDateTime now = ZonedDateTime.parse("2026-03-15T22:00:00Z");

		QuotaResultDto result = RedisQuotaServiceImpl.toResult(List.of(0L, 100L, 500L), 100, 3000, now);

		assertFalse(result.allowed());
		assertEquals(0L, result.remainingDaily());
		assertEquals(2500L, result.remainingMonthly());
		assertEquals(2 * 3600L, result.retryAfterSeconds());
	}

	@Test
	public void aUsedUpMonthlyQuotaStartsAgainOnTheFirstOfNextMonth() {
		ZonedDateTime now = ZonedDateTime.parse("2026-03-30T00:00:00Z");

		QuotaResultDto result = RedisQuotaServiceImpl.toResult(List.of(0L, 10L, 3000L), 100, 3000, now);

		assertFalse(result.allowed());
		assertEquals(2 * 24 * 3600L, result.retryAfterSeconds());
		assertEquals(0L, result.remainingMonthly());
	}

	@Test
	public void aQuotaOfOnlyOnePeriodReportsTheOtherAsNotLimited() {
		QuotaResultDto result = RedisQuotaServiceImpl.toResult(List.of(1L, 3L, 0L), 10, 0,
				ZonedDateTime.parse("2026-03-15T10:00:00Z"));

		assertTrue(result.allowed());
		assertEquals(7L, result.remainingDaily());
		assertEquals(-1L, result.remainingMonthly());
	}

	@Test
	@SuppressWarnings("unchecked")
	public void aScopeWithItsOwnQuotaUsesItsOwnCounters() {
		doReturn(Flux.just(List.of(1L, 1L, 1L))).when(redisTemplate).execute(any(RedisScript.class), anyList(), anyList());

		StepVerifier.create(service.consume("route/abc123", "key:abc", new QuotaConfigDto(50L, null))).assertNext(result -> {
			assertTrue(result.allowed());
			assertEquals(49L, result.remainingDaily());
			assertEquals(-1L, result.remainingMonthly());
		}).verifyComplete();

		ArgumentCaptor<List<String>> keys = ArgumentCaptor.forClass(List.class);
		ArgumentCaptor<List<String>> args = ArgumentCaptor.forClass(List.class);
		verify(redisTemplate).execute(any(RedisScript.class), keys.capture(), args.capture());
		assertEquals("gateway_quota.{route/abc123:key:abc}.day.20260315", keys.getValue().get(0));
		assertEquals("50", args.getValue().get(0));
		assertEquals("0", args.getValue().get(1));
	}
}
