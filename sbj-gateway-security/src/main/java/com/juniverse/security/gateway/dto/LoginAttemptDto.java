package com.juniverse.security.gateway.dto;

import java.time.Instant;

/**
 * Failed sign in attempts of a user name: how many in a row, when the last one was and, once the limit
 * was reached, until when the user name is locked.
 *
 * @param failures    the consecutive failed attempts
 * @param lastFailure when the last one happened
 * @param lockedUntil until when it is locked, or {@code null} when it is not
 * @author Java Universe
 */
public record LoginAttemptDto(int failures, Instant lastFailure, Instant lockedUntil) {
}
