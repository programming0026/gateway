package com.juniverse.admin.gateway.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.juniverse.admin.gateway.dto.LoginAttemptDto;

/**
 * Limits the failed sign in attempts: after {@code admin.security.max-failed-attempts} wrong passwords in
 * a row for a user name (3 by default) the user name is locked for {@code admin.security.lockout-minutes}
 * (15 by default), even for the right password. A successful sign in clears the count, and so does the
 * time: a count that is older than the lock time is forgotten.
 * <p>
 * The user names that do not exist are counted too, so the lock cannot be used to find out which users
 * exist. The state is in memory: it is lost when the application restarts.
 *
 * @author Java Universe
 */
@Service
public class LoginAttemptService {

	/** Above this many user names the entries that do not matter any more are removed. */
	private static final int CLEANUP_THRESHOLD = 10_000;

	/** The attempts by user name. */
	private final ConcurrentHashMap<String, LoginAttemptDto> attempts = new ConcurrentHashMap<>();

	/** The failed attempts that lock a user name. */
	private final int maxAttempts;

	/** How long a user name stays locked. */
	private final Duration lockDuration;

	/** The clock. */
	private final Clock clock;

	/**
	 * Creates the service with the settings of the application.
	 *
	 * @param maxAttempts the failed attempts that lock a user name
	 * @param lockMinutes the minutes a user name stays locked
	 */
	@Autowired
	public LoginAttemptService(@Value("${admin.security.max-failed-attempts:3}") int maxAttempts,
			@Value("${admin.security.lockout-minutes:15}") long lockMinutes) {
		this(maxAttempts, Duration.ofMinutes(lockMinutes), Clock.systemUTC());
	}

	/**
	 * Creates the service with an explicit clock (for the tests).
	 *
	 * @param maxAttempts  the failed attempts that lock a user name
	 * @param lockDuration how long a user name stays locked
	 * @param clock        the clock
	 */
	LoginAttemptService(int maxAttempts, Duration lockDuration, Clock clock) {
		this.maxAttempts = Math.max(1, maxAttempts);
		this.lockDuration = lockDuration;
		this.clock = clock;
	}

	/**
	 * Tells for how long a user name is locked.
	 *
	 * @param username the user name
	 * @return the time left, or empty when it is not locked
	 */
	public Optional<Duration> lockRemaining(String username) {
		LoginAttemptDto attempt = attempts.get(key(username));
		if (attempt == null || attempt.lockedUntil() == null) {
			return Optional.empty();
		}
		Duration left = Duration.between(clock.instant(), attempt.lockedUntil());
		return left.isNegative() || left.isZero() ? Optional.empty() : Optional.of(left);
	}

	/**
	 * Counts a failed attempt; the one that reaches the limit locks the user name.
	 *
	 * @param username the user name
	 */
	public void recordFailure(String username) {
		Instant now = clock.instant();
		attempts.compute(key(username), (name, current) -> {
			boolean stale = current == null || current.lastFailure().plus(lockDuration).isBefore(now);
			int failures = stale ? 1 : current.failures() + 1;
			Instant lockedUntil = failures >= maxAttempts ? now.plus(lockDuration) : null;
			return new LoginAttemptDto(failures, now, lockedUntil);
		});
		if (attempts.size() > CLEANUP_THRESHOLD) {
			attempts.values().removeIf(attempt -> attempt.lastFailure().plus(lockDuration).isBefore(now));
		}
	}

	/**
	 * Forgets the failed attempts of a user name (it signed in).
	 *
	 * @param username the user name
	 */
	public void reset(String username) {
		attempts.remove(key(username));
	}

	/**
	 * Normalizes a user name: the lock does not depend on the case or on the spaces around it.
	 *
	 * @param username the user name
	 * @return the key
	 */
	private static String key(String username) {
		return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
	}

}
