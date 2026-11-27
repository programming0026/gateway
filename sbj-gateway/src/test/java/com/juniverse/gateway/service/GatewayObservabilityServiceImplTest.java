package com.juniverse.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import com.juniverse.gateway.dto.RequestSummaryDto;
import com.juniverse.gateway.enums.RejectionReason;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

/**
 * Unit tests for {@link GatewayObservabilityServiceImpl}.
 */
public class GatewayObservabilityServiceImplTest {

	private final SimpleMeterRegistry registry = new SimpleMeterRegistry();

	private final GatewayObservabilityServiceImpl service = new GatewayObservabilityServiceImpl(registry);

	@Test
	public void countsRejectionsPerRouteAndReason() {
		service.rejected("a", RejectionReason.RATE_LIMIT);
		service.rejected("a", RejectionReason.RATE_LIMIT);
		service.rejected("a", RejectionReason.AUTHENTICATION);
		service.rejected(null, RejectionReason.IP_RULES);

		assertEquals(2.0, registry.get("gateway.rejections").tags("route", "a", "reason", "RATE_LIMIT").counter().count());
		assertEquals(1.0, registry.get("gateway.rejections").tags("route", "a", "reason", "AUTHENTICATION").counter().count());
		assertEquals(1.0, registry.get("gateway.rejections").tags("route", "-", "reason", "IP_RULES").counter().count());
	}

	@Test
	public void timesRequestsWithBoundedTags() {
		service.completed(new RequestSummaryDto("GET", "/a/1", "a", 200, TimeUnit.MILLISECONDS.toNanos(30), "10.0.0.1",
				"key:abc", "id-1"));
		service.completed(new RequestSummaryDto("GET", "/a/2", "a", 200, TimeUnit.MILLISECONDS.toNanos(10), "10.0.0.2",
				"-", "id-2"));

		io.micrometer.core.instrument.Timer timer = registry.get("gateway.http.requests")
				.tags("route", "a", "method", "GET", "status", "200").timer();
		assertEquals(2, timer.count());
		assertEquals(40.0, timer.totalTime(TimeUnit.MILLISECONDS), 0.5);
		// IPs, paths and identities are not tags
		assertEquals(3, timer.getId().getTags().size());
	}
}
