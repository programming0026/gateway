package com.juniverse.gateway.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Provides the {@link Clock} used for time based validations (JWT and API key
 * expiration), which makes them testable.
 *
 * @author Java Universe
 */
@Configuration
public class ClockConfig {

	/**
	 * System UTC clock.
	 *
	 * @return the clock
	 */
	@Bean
	public Clock clock() {
		return Clock.systemUTC();
	}

}
