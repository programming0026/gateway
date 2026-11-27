package com.juniverse.gateway.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * Tests for {@link RefreshableCache}.
 */
class RefreshableCacheTest {

	@Test
	void loadsOnceAndReloadsAfterTheInvalidation() {
		AtomicInteger loads = new AtomicInteger();
		RefreshableCache<Integer> cache = new RefreshableCache<>(Mono.fromSupplier(loads::incrementAndGet), 60);
		Mono<Integer> view = cache.get();

		StepVerifier.create(view).expectNext(1).verifyComplete();
		StepVerifier.create(view).expectNext(1).verifyComplete();
		assertEquals(1, loads.get());

		cache.invalidate();

		// A view taken before the invalidation reads the new value too
		StepVerifier.create(view).expectNext(2).verifyComplete();
		StepVerifier.create(cache.get()).expectNext(2).verifyComplete();
		assertEquals(2, loads.get());
	}

	@Test
	void doesNotLoadUntilItIsSubscribed() {
		AtomicInteger loads = new AtomicInteger();
		RefreshableCache<Integer> cache = new RefreshableCache<>(Mono.fromSupplier(loads::incrementAndGet), 60);

		cache.get();
		cache.invalidate();

		assertEquals(0, loads.get());
	}
}
