package com.juniverse.gateway.util;

import java.util.concurrent.atomic.AtomicReference;

import reactor.core.publisher.Mono;

/**
 * A cached reactive source that can be emptied on demand: the next subscriber loads it again. It is
 * how a configuration snapshot is refreshed as soon as sbj-admin-gateway says it changed, instead of
 * waiting for the time to live to end.
 *
 * @param <T> the value type
 * @author Java Universe
 */
public final class RefreshableCache<T> {

	/** Where the value comes from. */
	private final Mono<T> source;

	/** The seconds a successful value is cached. */
	private final long ttlSeconds;

	/** The current cache; it is replaced on {@link #invalidate()}. */
	private final AtomicReference<Mono<T>> current;

	/**
	 * Creates the cache.
	 *
	 * @param source     the source to cache
	 * @param ttlSeconds the seconds a successful value is cached
	 */
	public RefreshableCache(Mono<T> source, long ttlSeconds) {
		this.source = source;
		this.ttlSeconds = ttlSeconds;
		this.current = new AtomicReference<>(ReactiveCacheUtils.cache(source, ttlSeconds));
	}

	/**
	 * The cached value. Every subscription reads the cache that is current at that moment.
	 *
	 * @return the cached source
	 */
	public Mono<T> get() {
		return Mono.defer(current::get);
	}

	/**
	 * Forgets the cached value: the next subscription loads it again.
	 */
	public void invalidate() {
		current.set(ReactiveCacheUtils.cache(source, ttlSeconds));
	}
}
