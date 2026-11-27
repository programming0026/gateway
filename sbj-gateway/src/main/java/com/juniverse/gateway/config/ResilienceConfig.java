package com.juniverse.gateway.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.cloud.circuitbreaker.resilience4j.ReactiveResilience4JCircuitBreakerFactory;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JConfigBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;

/**
 * Settings shared by the circuit breakers of the routes that enable one. Spring's default time
 * limiter cuts every call at one second, which would break slow but healthy services, so it is
 * replaced by a long limit; the real timeout of a route is its {@code response_timeout_ms}.
 *
 * @author Java Universe
 */
@Configuration
public class ResilienceConfig {

	/**
	 * Default settings of every circuit breaker.
	 *
	 * @param slidingWindowSize    calls the failure rate is calculated over
	 * @param minimumCalls         calls needed before the failure rate is evaluated
	 * @param failureRateThreshold percentage of failed calls that opens the circuit
	 * @param waitSecondsInOpen    seconds the circuit stays open before trying again
	 * @param timeoutSeconds       longest time a protected call can take
	 * @return the customizer
	 */
	@Bean
	public Customizer<ReactiveResilience4JCircuitBreakerFactory> circuitBreakerDefaults(
			@Value("${gateway.resilience.sliding-window-size:20}") int slidingWindowSize,
			@Value("${gateway.resilience.minimum-calls:10}") int minimumCalls,
			@Value("${gateway.resilience.failure-rate-threshold:50}") float failureRateThreshold,
			@Value("${gateway.resilience.wait-seconds-in-open:30}") long waitSecondsInOpen,
			@Value("${gateway.resilience.timeout-seconds:300}") long timeoutSeconds) {
		return factory -> factory.configureDefault(id -> new Resilience4JConfigBuilder(id)
				.circuitBreakerConfig(CircuitBreakerConfig.custom().slidingWindowSize(slidingWindowSize)
						.minimumNumberOfCalls(minimumCalls).failureRateThreshold(failureRateThreshold)
						.waitDurationInOpenState(Duration.ofSeconds(waitSecondsInOpen)).build())
				.timeLimiterConfig(TimeLimiterConfig.custom().timeoutDuration(Duration.ofSeconds(timeoutSeconds))
						.build())
				.build());
	}
}
