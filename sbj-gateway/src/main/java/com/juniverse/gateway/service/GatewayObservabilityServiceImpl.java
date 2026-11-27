package com.juniverse.gateway.service;

import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.juniverse.gateway.dto.RequestSummaryDto;
import com.juniverse.gateway.enums.RejectionReason;
import com.juniverse.gateway.util.Constants;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/**
 * Default {@link GatewayObservabilityService}. The access log goes to the logger
 * {@code gateway.access} (so it can be routed or silenced on its own) and the metrics to Micrometer
 * (Prometheus on the management port). The tags are bounded: route names and status codes only,
 * never IPs, paths or identities.
 *
 * @author Java Universe
 */
@Service
public class GatewayObservabilityServiceImpl implements GatewayObservabilityService {

	/** The access log. */
	private static final Logger ACCESS_LOG = LoggerFactory.getLogger(Constants.ACCESS_LOGGER_NAME);

	/** The meter registry. */
	private final MeterRegistry registry;

	/**
	 * Instantiates the service.
	 *
	 * @param registry the meter registry
	 */
	public GatewayObservabilityServiceImpl(MeterRegistry registry) {
		this.registry = registry;
	}

	/**
	 * Counts a rejected request.
	 *
	 * @param route  the route name, or null
	 * @param reason the reason
	 */
	@Override
	public void rejected(String route, RejectionReason reason) {
		registry.counter(Constants.REJECTIONS_METRIC, "route", routeTag(route), "reason", reason.name()).increment();
	}

	/**
	 * Logs and times a finished request.
	 *
	 * @param summary the request
	 */
	@Override
	public void completed(RequestSummaryDto summary) {
		Timer.builder(Constants.REQUESTS_METRIC)
				.tags("route", routeTag(summary.route()), "method", summary.method(), "status",
						String.valueOf(summary.status()))
				.register(registry).record(summary.durationNanos(), TimeUnit.NANOSECONDS);
		if (ACCESS_LOG.isInfoEnabled()) {
			ACCESS_LOG.info("{} {} route={} status={} duration={}ms ip={} identity={} correlationId={}",
					summary.method(), summary.path(), summary.route(), summary.status(),
					TimeUnit.NANOSECONDS.toMillis(summary.durationNanos()), summary.clientIp(), summary.identity(),
					summary.correlationId());
		}
	}

	private static String routeTag(String route) {
		return route == null || route.isBlank() ? Constants.NO_VALUE : route;
	}
}
