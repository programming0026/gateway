package com.juniverse.gateway.dto;

/**
 * What the gateway knows about a finished request, for the access log and the metrics.
 *
 * @param method        the HTTP method
 * @param path          the request path (never the query string: it may carry secrets)
 * @param route         the matched route name, or {@code -} when none matched
 * @param status        the HTTP status of the response, or 0 when unknown
 * @param durationNanos the time the gateway spent on the request
 * @param clientIp      the client IP address, or {@code -}
 * @param identity      the authenticated caller (never the credential), or {@code -}
 * @param correlationId the correlation id of the request
 * @author Java Universe
 */
public record RequestSummaryDto(String method, String path, String route, int status, long durationNanos,
		String clientIp, String identity, String correlationId) {
}
