package com.juniverse.gateway.dto;

/**
 * Result of consuming one request of a quota.
 *
 * @param allowed           whether the request is allowed
 * @param remainingDaily    requests left today, or -1 when there is no daily quota
 * @param remainingMonthly  requests left this month, or -1 when there is no monthly quota
 * @param retryAfterSeconds when rejected, seconds until the exhausted quota starts again; otherwise 0
 * @author Java Universe
 */
public record QuotaResultDto(boolean allowed, long remainingDaily, long remainingMonthly, long retryAfterSeconds) {
}
