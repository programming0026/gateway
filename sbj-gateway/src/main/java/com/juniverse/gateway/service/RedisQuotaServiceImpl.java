package com.juniverse.gateway.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Service;

import com.juniverse.gateway.dto.QuotaConfigDto;
import com.juniverse.gateway.dto.QuotaResultDto;
import com.juniverse.gateway.util.Constants;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * Quota backed by Redis, so the counters are shared by all the gateway instances. The check and the
 * consumption of both quotas run in one Lua script. The periods are UTC days and months. If Redis fails
 * the request is allowed (fail open, like the rate limit).
 *
 * @author Java Universe
 */
@Service
@Slf4j
public class RedisQuotaServiceImpl implements QuotaService {

	/** Key format of the day counter. */
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

	/** Key format of the month counter. */
	private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyyMM");

	/** Seconds the day counter lives: a day plus a margin. */
	private static final long DAY_TTL_SECONDS = Duration.ofHours(48).toSeconds();

	/** Seconds the month counter lives: 31 days plus a margin. */
	private static final long MONTH_TTL_SECONDS = Duration.ofDays(33).toSeconds();

	/** The Redis template. */
	private final ReactiveStringRedisTemplate redisTemplate;

	/** The rate limit config service (it holds the quotas). */
	private final RateLimitConfigService rateLimitConfigService;

	/** The clock. */
	private final Clock clock;

	/** The quota Lua script. */
	private final RedisScript<List<Long>> script;

	/**
	 * Instantiates the service.
	 *
	 * @param redisTemplate          the Redis template
	 * @param rateLimitConfigService the rate limit config service
	 * @param clock                  the clock
	 */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	public RedisQuotaServiceImpl(ReactiveStringRedisTemplate redisTemplate,
			RateLimitConfigService rateLimitConfigService, Clock clock) {
		this.redisTemplate = redisTemplate;
		this.rateLimitConfigService = rateLimitConfigService;
		this.clock = clock;
		DefaultRedisScript<List<Long>> redisScript = new DefaultRedisScript<>();
		redisScript.setScriptSource(new ResourceScriptSource(new ClassPathResource(Constants.QUOTA_SCRIPT_PATH)));
		redisScript.setResultType((Class) List.class);
		this.script = redisScript;
	}

	/**
	 * Consumes one request of the quota.
	 *
	 * @param routeName the route name
	 * @param identity  the identity of the caller
	 * @return the result, or empty when the route has no quota
	 */
	@Override
	public Mono<QuotaResultDto> consume(String routeName, String identity) {
		return rateLimitConfigService.findQuotaByRoute(routeName).flatMap(quota -> execute(routeName, identity, quota));
	}

	/**
	 * Consumes one request of the quota of a scope, with the quota given.
	 *
	 * @param scope    where the counters live
	 * @param identity the identity of the caller
	 * @param quota    the quota
	 * @return the result
	 */
	@Override
	public Mono<QuotaResultDto> consume(String scope, String identity, QuotaConfigDto quota) {
		return execute(scope, identity, quota);
	}

	private Mono<QuotaResultDto> execute(String routeName, String identity, QuotaConfigDto quota) {
		ZonedDateTime now = ZonedDateTime.now(clock.withZone(ZoneOffset.UTC));
		String bucket = Constants.QUOTA_KEY_PREFIX + ".{" + routeName + ":" + identity + "}";
		List<String> keys = List.of(bucket + ".day." + DAY.format(now), bucket + ".month." + MONTH.format(now));
		long daily = quota.daily() == null ? 0 : quota.daily();
		long monthly = quota.monthly() == null ? 0 : quota.monthly();
		List<String> args = List.of(String.valueOf(daily), String.valueOf(monthly), String.valueOf(DAY_TTL_SECONDS),
				String.valueOf(MONTH_TTL_SECONDS));
		return redisTemplate.execute(script, keys, args).reduce(new java.util.ArrayList<Long>(), (all, values) -> {
			all.addAll(values);
			return all;
		}).map(values -> toResult(values, daily, monthly, now)).onErrorResume(error -> {
			log.error("Quota unavailable; allowing the request for route {} and caller {}", routeName, identity,
					error);
			return Mono.just(new QuotaResultDto(true, -1L, -1L, 0L));
		});
	}

	/**
	 * Interprets the answer of the script.
	 *
	 * @param values  {allowed, used today, used this month}
	 * @param daily   the daily quota, 0 for none
	 * @param monthly the monthly quota, 0 for none
	 * @param now     the current time (UTC)
	 * @return the result
	 */
	static QuotaResultDto toResult(List<Long> values, long daily, long monthly, ZonedDateTime now) {
		boolean allowed = values.get(0) == 1L;
		long usedDay = values.size() > 1 ? values.get(1) : 0L;
		long usedMonth = values.size() > 2 ? values.get(2) : 0L;
		long remainingDaily = daily > 0 ? Math.max(0, daily - usedDay) : -1L;
		long remainingMonthly = monthly > 0 ? Math.max(0, monthly - usedMonth) : -1L;
		long retryAfter = 0L;
		if (!allowed) {
			boolean monthExhausted = monthly > 0 && usedMonth >= monthly;
			ZonedDateTime next = monthExhausted ? firstOfNextMonth(now) : now.toLocalDate().plusDays(1)
					.atStartOfDay(ZoneOffset.UTC);
			retryAfter = Math.max(1L, Duration.between(now, next).toSeconds());
		}
		return new QuotaResultDto(allowed, remainingDaily, remainingMonthly, retryAfter);
	}

	private static ZonedDateTime firstOfNextMonth(ZonedDateTime now) {
		LocalDate first = now.toLocalDate().withDayOfMonth(1).plusMonths(1);
		return first.atStartOfDay(ZoneOffset.UTC);
	}
}
