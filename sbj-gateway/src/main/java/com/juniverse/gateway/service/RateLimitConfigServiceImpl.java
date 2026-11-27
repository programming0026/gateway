package com.juniverse.gateway.service;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.juniverse.gateway.dto.QuotaConfigDto;
import com.juniverse.gateway.dto.RateLimitConfigDto;
import com.juniverse.gateway.dto.RouteRateLimitDto;
import com.juniverse.gateway.model.RateLimit;
import com.juniverse.gateway.repository.RateLimitRepository;
import com.juniverse.gateway.util.RefreshableCache;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * Default {@link RateLimitConfigService}. The active limits are loaded from the
 * database as a single snapshot that is cached for a short time, so the
 * database is not queried on every request and changes made by admin-gateway
 * are applied without restarting the gateway.
 *
 * @author Java Universe
 */
@Service
@Slf4j
public class RateLimitConfigServiceImpl implements RateLimitConfigService, CacheRefreshable {

	/** The default configuration used by routes without an active limit. */
	private final RateLimitConfigDto defaultConfig;

	/** Cached snapshot of the active limits indexed by route name. */
	private final RefreshableCache<Map<String, RouteRateLimitDto>> cache;

	/** The cached snapshot (always the current cache). */
	private final Mono<Map<String, RouteRateLimitDto>> snapshot;

	/**
	 * Instantiates a new rate limit config service.
	 *
	 * @param rateLimitRepository  the rate limit repository
	 * @param defaultReplenishRate the default replenish rate
	 * @param defaultBurstCapacity the default burst capacity
	 * @param cacheSeconds         the seconds the snapshot is cached
	 */
	public RateLimitConfigServiceImpl(RateLimitRepository rateLimitRepository,
			@Value("${gateway.rate-limit.default-replenish-rate:10}") int defaultReplenishRate,
			@Value("${gateway.rate-limit.default-burst-capacity:20}") int defaultBurstCapacity,
			@Value("${gateway.rate-limit.config-cache-seconds:30}") long cacheSeconds) {
		this.defaultConfig = new RateLimitConfigDto(defaultReplenishRate, defaultBurstCapacity);
		this.cache = new RefreshableCache<>(rateLimitRepository.findAllByActiveTrue()
				.filter(this::isValid)
				.collectMap(RateLimit::getRouteName,
						this::toRouteLimit),
				cacheSeconds);
		this.snapshot = cache.get();
	}

	/**
	 * Finds the rate limit configuration of a route.
	 *
	 * @param routeName the route name
	 * @return the configuration
	 */
	@Override
	public Mono<RateLimitConfigDto> findByRoute(String routeName) {
		return snapshot.map(limits -> limits.containsKey(routeName) ? limits.get(routeName).client() : defaultConfig)
				.onErrorResume(error -> {
					log.error("Unable to load rate limits; using the default configuration for route {}", routeName,
							error);
					return Mono.just(defaultConfig);
				});
	}

	/**
	 * Finds the identity limit of a route.
	 *
	 * @param routeName the route name
	 * @return the configuration, or empty
	 */
	@Override
	public Mono<RateLimitConfigDto> findIdentityByRoute(String routeName) {
		return snapshot.flatMap(limits -> {
			RouteRateLimitDto limit = limits.get(routeName);
			return limit == null || limit.identity() == null ? Mono.<RateLimitConfigDto>empty()
					: Mono.just(limit.identity());
		}).onErrorResume(error -> {
			log.error("Unable to load rate limits; no identity limit for route {}", routeName, error);
			return Mono.empty();
		});
	}

	/**
	 * Finds the quota of a route.
	 *
	 * @param routeName the route name
	 * @return the quota, or empty
	 */
	@Override
	public Mono<QuotaConfigDto> findQuotaByRoute(String routeName) {
		return snapshot.flatMap(limits -> {
			RouteRateLimitDto limit = limits.get(routeName);
			return limit == null || !limit.quota().isActive() ? Mono.<QuotaConfigDto>empty() : Mono.just(limit.quota());
		}).onErrorResume(error -> {
			log.error("Unable to load rate limits; no quota for route {}", routeName, error);
			return Mono.empty();
		});
	}

	/**
	 * Converts a stored limit; the identity limit is kept only when both of its values are positive.
	 *
	 * @param limit the limit
	 * @return the limits of the route
	 */
	private RouteRateLimitDto toRouteLimit(RateLimit limit) {
		RateLimitConfigDto identity = limit.getIdentityReplenishRate() != null && limit.getIdentityReplenishRate() > 0
				&& limit.getIdentityBurstCapacity() != null && limit.getIdentityBurstCapacity() > 0
						? new RateLimitConfigDto(limit.getIdentityReplenishRate(), limit.getIdentityBurstCapacity())
						: null;
		QuotaConfigDto quota = new QuotaConfigDto(positiveOrNull(limit.getDailyQuota()),
				positiveOrNull(limit.getMonthlyQuota()));
		return new RouteRateLimitDto(new RateLimitConfigDto(limit.getReplenishRate(), limit.getBurstCapacity()),
				identity, quota);
	}

	private static Long positiveOrNull(Long value) {
		return value != null && value > 0 ? value : null;
	}

	/**
	 * Checks that a stored limit is usable (positive values and a route name).
	 *
	 * @param limit the limit
	 * @return {@code true} if valid
	 */
	private boolean isValid(RateLimit limit) {
		boolean valid = limit.getRouteName() != null && limit.getReplenishRate() != null
				&& limit.getReplenishRate() > 0 && limit.getBurstCapacity() != null && limit.getBurstCapacity() > 0;
		if (!valid) {
			log.warn("Ignoring invalid rate limit with id {}", limit.getId());
		}
		return valid;
	}


	/**
	 * Drops the cached snapshot; the next request loads it again.
	 */
	@Override
	public void refresh() {
		cache.invalidate();
	}
}
