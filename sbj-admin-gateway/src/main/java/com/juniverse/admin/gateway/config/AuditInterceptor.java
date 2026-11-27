package com.juniverse.admin.gateway.config;


import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.juniverse.admin.gateway.enums.AuditAction;
import com.juniverse.admin.gateway.service.AuditLogService;
import com.juniverse.admin.gateway.util.Constants;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/**
 * Records in the audit log every successful change (POST, PUT, DELETE) made through the
 * administration API: who, what kind of change, which resource and item. The data of the request
 * is not kept. The id of a created item comes from the {@code Location} header of the response.
 *
 * @author Java Universe
 */
@Component
@RequiredArgsConstructor
public class AuditInterceptor implements HandlerInterceptor {

	/** The audit log service. */
	private final AuditLogService auditLogService;

	/**
	 * Records the change once the request finished.
	 *
	 * @param request  the request
	 * @param response the response
	 * @param handler  the handler
	 * @param error    the exception that ended the request, if any
	 */
	@Override
	public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
			Exception error) {
		AuditAction action = actionOf(request.getMethod());
		int status = response.getStatus();
		if (action == null || error != null || status < 200 || status >= 300) {
			return;
		}
		String[] segments = pathAfterBase(request.getRequestURI());
		if (segments.length == 0 || segments[0].isEmpty()
				|| Constants.AUDIT_IGNORED_RESOURCE_PREVIEWS.equals(segments[0])) {
			return;
		}
		String resourceId = segments.length > 1 ? segments[1] : lastSegment(response.getHeader(HttpHeaders.LOCATION));
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		String actor = authentication == null ? Constants.UNKNOWN_ACTOR : authentication.getName();
		auditLogService.record(actor, action, segments[0], resourceId, request.getRemoteAddr());
	}

	/**
	 * Maps an HTTP method to the kind of change.
	 *
	 * @param method the HTTP method
	 * @return the action, or null for methods that do not change anything
	 */
	static AuditAction actionOf(String method) {
		if (HttpMethod.POST.matches(method)) {
			return AuditAction.CREATE;
		}
		if (HttpMethod.PUT.matches(method) || HttpMethod.PATCH.matches(method)) {
			return AuditAction.UPDATE;
		}
		return HttpMethod.DELETE.matches(method) ? AuditAction.DELETE : null;
	}

	/**
	 * Splits the part of the path after the base path of the administration API.
	 *
	 * @param uri the request URI
	 * @return the segments: resource, then item id
	 */
	static String[] pathAfterBase(String uri) {
		if (uri == null || !uri.startsWith(Constants.API_BASE_PATH + "/")) {
			return new String[0];
		}
		return uri.substring(Constants.API_BASE_PATH.length() + 1).split("/");
	}

	private static String lastSegment(String location) {
		if (location == null || location.isBlank()) {
			return null;
		}
		String clean = location.endsWith("/") ? location.substring(0, location.length() - 1) : location;
		return clean.substring(clean.lastIndexOf('/') + 1);
	}

}
