package com.juniverse.gateway.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.juniverse.gateway.dto.RateLimitConfigDto;
import com.juniverse.gateway.model.RateLimit;
import com.juniverse.gateway.repository.RateLimitRepository;

import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

/**
 * Unit tests for {@link RateLimitConfigServiceImpl}.
 */
public class RateLimitConfigServiceImplTest {

	private static final RateLimitConfigDto DEFAULT = new RateLimitConfigDto(10, 20);

	private RateLimitRepository repository;

	@BeforeEach
	public void setUp() {
		repository = mock(RateLimitRepository.class);
	}

	private RateLimitConfigServiceImpl newService() {
		return new RateLimitConfigServiceImpl(repository, DEFAULT.replenishRate(), DEFAULT.burstCapacity(), 60);
	}

	@Test
	public void returnsTheConfiguredLimitOfTheRoute() {
		when(repository.findAllByActiveTrue())
				.thenReturn(Flux.just(RateLimit.builder().routeName("a").replenishRate(1).burstCapacity(2).build()));

		StepVerifier.create(newService().findByRoute("a")).expectNext(new RateLimitConfigDto(1, 2)).verifyComplete();
	}

	@Test
	public void returnsTheDefaultWhenTheRouteHasNoLimit() {
		when(repository.findAllByActiveTrue()).thenReturn(Flux.empty());

		StepVerifier.create(newService().findByRoute("unknown")).expectNext(DEFAULT).verifyComplete();
	}

	@Test
	public void ignoresInvalidLimits() {
		when(repository.findAllByActiveTrue())
				.thenReturn(Flux.just(RateLimit.builder().routeName("a").replenishRate(0).burstCapacity(2).build()));

		StepVerifier.create(newService().findByRoute("a")).expectNext(DEFAULT).verifyComplete();
	}

	@Test
	public void returnsTheDefaultWhenTheDatabaseFails() {
		when(repository.findAllByActiveTrue()).thenReturn(Flux.error(new IllegalStateException("db down")));

		StepVerifier.create(newService().findByRoute("a")).expectNext(DEFAULT).verifyComplete();
	}

	@Test
	public void cachesTheSnapshot() {
		when(repository.findAllByActiveTrue())
				.thenReturn(Flux.just(RateLimit.builder().routeName("a").replenishRate(1).burstCapacity(2).build()));
		RateLimitConfigServiceImpl service = newService();

		service.findByRoute("a").block();
		service.findByRoute("a").block();

		verify(repository, times(1)).findAllByActiveTrue();
	}


	@Test
	public void returnsTheIdentityLimitWhenBothValuesArePositive() {
		when(repository.findAllByActiveTrue()).thenReturn(Flux.just(RateLimit.builder().routeName("a")
				.replenishRate(1).burstCapacity(2).identityReplenishRate(20).identityBurstCapacity(40).build()));

		StepVerifier.create(newService().findIdentityByRoute("a")).expectNext(new RateLimitConfigDto(20, 40))
				.verifyComplete();
	}

	@Test
	public void hasNoIdentityLimitWhenNotConfiguredOrIncomplete() {
		when(repository.findAllByActiveTrue()).thenReturn(Flux.just(
				RateLimit.builder().routeName("a").replenishRate(1).burstCapacity(2).build(),
				RateLimit.builder().routeName("b").replenishRate(1).burstCapacity(2).identityReplenishRate(5).build(),
				RateLimit.builder().routeName("c").replenishRate(1).burstCapacity(2).identityReplenishRate(0)
						.identityBurstCapacity(5).build()));
		RateLimitConfigServiceImpl service = newService();

		StepVerifier.create(service.findIdentityByRoute("a")).verifyComplete();
		StepVerifier.create(service.findIdentityByRoute("b")).verifyComplete();
		StepVerifier.create(service.findIdentityByRoute("c")).verifyComplete();
		StepVerifier.create(service.findIdentityByRoute("unknown")).verifyComplete();
		// The per IP limit of those routes is not affected
		StepVerifier.create(service.findByRoute("b")).expectNext(new RateLimitConfigDto(1, 2)).verifyComplete();
	}

	@Test
	public void hasNoIdentityLimitWhenTheDatabaseFails() {
		when(repository.findAllByActiveTrue()).thenReturn(Flux.error(new IllegalStateException("db down")));

		StepVerifier.create(newService().findIdentityByRoute("a")).verifyComplete();
	}

	@Test
	public void refreshReloadsTheLimitsAtOnce() {
		java.util.concurrent.atomic.AtomicInteger queries = new java.util.concurrent.atomic.AtomicInteger();
		// A real repository query runs again every time it is subscribed
		when(repository.findAllByActiveTrue()).thenReturn(Flux.defer(() -> queries.incrementAndGet() == 1
				? Flux.just(RateLimit.builder().routeName("a").replenishRate(1).burstCapacity(2).build())
				: Flux.just(RateLimit.builder().routeName("a").replenishRate(7).burstCapacity(9).build())));
		RateLimitConfigServiceImpl service = newService();

		StepVerifier.create(service.findByRoute("a")).expectNext(new RateLimitConfigDto(1, 2)).verifyComplete();
		StepVerifier.create(service.findByRoute("a")).expectNext(new RateLimitConfigDto(1, 2)).verifyComplete();

		service.refresh();

		StepVerifier.create(service.findByRoute("a")).expectNext(new RateLimitConfigDto(7, 9)).verifyComplete();
	}

	@Test
	public void returnsTheQuotaOfTheRoute() {
		when(repository.findAllByActiveTrue()).thenReturn(Flux.just(RateLimit.builder().routeName("a").replenishRate(1)
				.burstCapacity(2).dailyQuota(100L).monthlyQuota(3000L).build()));

		StepVerifier.create(newService().findQuotaByRoute("a"))
				.expectNext(new com.juniverse.gateway.dto.QuotaConfigDto(100L, 3000L)).verifyComplete();
	}

	@Test
	public void aQuotaMayHaveOnlyOnePeriodAndIgnoresNotPositiveValues() {
		when(repository.findAllByActiveTrue()).thenReturn(Flux.just(
				RateLimit.builder().routeName("a").replenishRate(1).burstCapacity(2).dailyQuota(50L).build(),
				RateLimit.builder().routeName("b").replenishRate(1).burstCapacity(2).dailyQuota(0L).monthlyQuota(-1L).build(),
				RateLimit.builder().routeName("c").replenishRate(1).burstCapacity(2).build()));
		RateLimitConfigServiceImpl service = newService();

		StepVerifier.create(service.findQuotaByRoute("a"))
				.expectNext(new com.juniverse.gateway.dto.QuotaConfigDto(50L, null)).verifyComplete();
		StepVerifier.create(service.findQuotaByRoute("b")).verifyComplete();
		StepVerifier.create(service.findQuotaByRoute("c")).verifyComplete();
		StepVerifier.create(service.findQuotaByRoute("unknown")).verifyComplete();
	}

	@Test
	public void hasNoQuotaWhenTheDatabaseFails() {
		when(repository.findAllByActiveTrue()).thenReturn(Flux.error(new IllegalStateException("db down")));

		StepVerifier.create(newService().findQuotaByRoute("a")).verifyComplete();
	}
}
