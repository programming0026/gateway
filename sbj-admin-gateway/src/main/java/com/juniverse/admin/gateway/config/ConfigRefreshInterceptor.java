package com.juniverse.admin.gateway.config;

import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.juniverse.admin.gateway.client.GatewayRefreshClient;
import com.juniverse.admin.gateway.util.Constants;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Asks the gateway to drop its cached rules after a successful change of the IP rules, rate limits,
 * route security or required headers, so the change takes effect at once instead of when the gateway
 * cache expires (30 seconds). It runs when the request is over, which is after the transaction of the
 * service committed, so the gateway reads the new data. A failure is only logged: the change is
 * saved and the gateway will see it when its cache expires. The routes and the CORS rules ask for
 * their own refresh through {@code RouteChangedEvent}; the API keys are not cached by the gateway.
 *
 * @author Java Universe
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ConfigRefreshInterceptor implements HandlerInterceptor {

	/** Resources (first path segment) whose rules the gateway caches. */
	private static final Set<String> CACHED_RESOURCES = Set.of("ip-range-rules", "rate-limits", "route-securities",
			"required-headers");

	/** The gateway refresh client. */
	private final GatewayRefreshClient gatewayRefreshClient;

	/**
	 * Requests the refresh once the request finished.
	 *
	 * @param request  the request
	 * @param response the response
	 * @param handler  the handler
	 * @param error    the exception that ended the request, if any
	 */
	@Override
	public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
			Exception error) {
		int status = response.getStatus();
		if (AuditInterceptor.actionOf(request.getMethod()) == null || error != null || status < 200 || status >= 300) {
			return;
		}
		String[] segments = AuditInterceptor.pathAfterBase(request.getRequestURI());
		if (segments.length == 0 || !CACHED_RESOURCES.contains(segments[0])) {
			return;
		}
		try {
			gatewayRefreshClient.refreshRoutes();
		} catch (RuntimeException e) {
			log.warn("The {} changed but the gateway could not be asked to drop its cache; it will see the change "
					+ "when its cache expires", segments[0], e);
		}
	}
}
