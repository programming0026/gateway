package com.juniverse.gateway.service;

import com.juniverse.gateway.dto.RequestSummaryDto;
import com.juniverse.gateway.enums.RejectionReason;

/**
 * Access log and metrics of the gateway.
 *
 * @author Java Universe
 */
public interface GatewayObservabilityService {

	/**
	 * Counts a request rejected by a policy of the gateway.
	 *
	 * @param route  the route name, or {@code null} when none matched
	 * @param reason the policy that rejected it
	 */
	void rejected(String route, RejectionReason reason);

	/**
	 * Writes the access log line of a finished request and records its duration.
	 *
	 * @param summary the request
	 */
	void completed(RequestSummaryDto summary);
}
