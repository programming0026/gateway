package com.juniverse.security.gateway.util;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * Time conversions. Every date and time of the gateway tables is stored in
 * UTC (sbj-gateway compares expirations against the UTC clock).
 *
 * @author Java Universe
 */
public final class TimeUtils {

	/**
	 * Instantiates a new time utils. Not intended to be instantiated.
	 */
	private TimeUtils() {
		throw new UnsupportedOperationException("Utility class");
	}

	/**
	 * Gets the current UTC date and time of a clock.
	 *
	 * @param clock the clock
	 * @return the current UTC date and time
	 */
	public static LocalDateTime now(Clock clock) {
		return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
	}

	/**
	 * Converts a stored UTC date and time into an instant.
	 *
	 * @param value the stored value (may be null)
	 * @return the instant, or null
	 */
	public static Instant toInstant(LocalDateTime value) {
		return value == null ? null : value.toInstant(ZoneOffset.UTC);
	}

	/**
	 * Converts an instant into the UTC date and time that is stored.
	 *
	 * @param value the instant (may be null)
	 * @return the UTC date and time, or null
	 */
	public static LocalDateTime toLocalDateTime(Instant value) {
		return value == null ? null : LocalDateTime.ofInstant(value, ZoneOffset.UTC);
	}

}
