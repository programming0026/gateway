package com.juniverse.gateway.util;

import java.time.Duration;

import reactor.core.publisher.Mono;

/**
 * Helpers to cache reactive sources.
 *
 * @author Java Universe
 */
public final class ReactiveCacheUtils {

	/**
	 * Instantiates a new reactive cache utils. Not intended to be instantiated.
	 */
	private ReactiveCacheUtils() {
		throw new UnsupportedOperationException("Utility class");
	}

	/**
	 * Caches a source for a time. A failure is cached only for a few seconds
	 * ({@link Constants#CONFIG_CACHE_ERROR_TTL_SECONDS}) so the source is retried soon.
	 *
	 * @param source       the source to cache
	 * @param ttlSeconds   the seconds a successful value is cached
	 * @param <T>          the value type
	 * @return the cached source
	 */
	public static <T> Mono<T> cache(Mono<T> source, long ttlSeconds) {
		Duration ttl = Duration.ofSeconds(ttlSeconds);
		Duration errorTtl = Duration.ofSeconds(Constants.CONFIG_CACHE_ERROR_TTL_SECONDS);
		return source.cache(value -> ttl, error -> errorTtl, () -> ttl);
	}

}
