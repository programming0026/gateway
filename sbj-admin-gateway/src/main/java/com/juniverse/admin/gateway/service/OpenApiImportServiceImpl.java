package com.juniverse.admin.gateway.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.juniverse.admin.gateway.client.OpenApiDocumentLoader;
import com.juniverse.admin.gateway.dto.OpenApiImportRequestDto;
import com.juniverse.admin.gateway.dto.OpenApiImportResultDto;
import com.juniverse.admin.gateway.dto.OpenApiPlanDto;
import com.juniverse.admin.gateway.dto.OpenApiRouteItemDto;
import com.juniverse.admin.gateway.enums.OpenApiItemStatus;
import com.juniverse.admin.gateway.enums.RouteChangeType;
import com.juniverse.admin.gateway.enums.RouteMethod;
import com.juniverse.admin.gateway.event.RouteChangedEvent;
import com.juniverse.admin.gateway.model.RequiredHeader;
import com.juniverse.admin.gateway.model.Route;
import com.juniverse.admin.gateway.model.RouteSecurity;
import com.juniverse.admin.gateway.repository.RequiredHeaderRepository;
import com.juniverse.admin.gateway.repository.RouteRepository;
import com.juniverse.admin.gateway.repository.RouteSecurityRepository;

import lombok.RequiredArgsConstructor;

/**
 * Default {@link OpenApiImportService}. The routes, their securities and their required headers are
 * saved in one transaction, and the gateway is asked to reload once (not once per route).
 *
 * @author Java Universe
 */
@Service
@RequiredArgsConstructor
public class OpenApiImportServiceImpl implements OpenApiImportService {

	/** Downloads the documents. */
	private final OpenApiDocumentLoader documentLoader;

	/** Reads the documents. */
	private final OpenApiDocumentParser documentParser;

	/** Decides the routes. */
	private final OpenApiPlanner planner;

	/** The route repository. */
	private final RouteRepository routeRepository;

	/** The route security repository. */
	private final RouteSecurityRepository routeSecurityRepository;

	/** The required header repository. */
	private final RequiredHeaderRepository requiredHeaderRepository;

	/** The endpoints of the routes. */
	private final RouteEndpointService routeEndpointService;

	/** The event publisher: one event asks the gateway to reload its routes. */
	private final ApplicationEventPublisher eventPublisher;

	/**
	 * Shows what an import would do.
	 *
	 * @param request the document and the options
	 * @return the plan
	 */
	@Override
	@Transactional(readOnly = true)
	public OpenApiPlanDto preview(OpenApiImportRequestDto request) {
		return plan(request);
	}

	/**
	 * Creates the routes that do not exist yet.
	 *
	 * @param request the document and the options
	 * @return what was created
	 */
	@Override
	@Transactional
	public OpenApiImportResultDto importRoutes(OpenApiImportRequestDto request) {
		OpenApiPlanDto plan = plan(request);
		List<String> created = new ArrayList<>();
		List<String> skipped = new ArrayList<>();
		int securities = 0;
		int headers = 0;
		for (OpenApiRouteItemDto item : plan.items()) {
			if (item.status() != OpenApiItemStatus.NEW) {
				skipped.add(item.name());
				continue;
			}
			routeRepository.save(toRoute(item));
			if (!item.endpoints().isEmpty()) {
				routeEndpointService.replace(null, item.name(), item.endpoints());
			}
			created.add(item.name());
			if (item.authMode() != null) {
				RouteSecurity security = new RouteSecurity();
				security.setRouteName(item.name());
				security.setAuthMode(item.authMode());
				routeSecurityRepository.save(security);
				securities++;
			}
			for (String header : item.requiredHeaders()) {
				RequiredHeader required = new RequiredHeader();
				required.setRouteName(item.name());
				required.setHeaderName(header);
				requiredHeaderRepository.save(required);
				headers++;
			}
		}
		if (!created.isEmpty()) {
			eventPublisher.publishEvent(new RouteChangedEvent(null, RouteChangeType.CREATED));
		}
		return new OpenApiImportResultDto(created, skipped, securities, headers, plan.warnings());
	}

	private OpenApiPlanDto plan(OpenApiImportRequestDto request) {
		boolean fromUrl = request.url() != null && !request.url().isBlank();
		String text = fromUrl ? documentLoader.load(request.url()) : request.content();
		List<Route> routes = routeRepository.findAll();
		Set<String> names = new HashSet<>();
		Map<String, String> keys = new HashMap<>();
		for (Route route : routes) {
			names.add(route.getName());
			keys.put(OpenApiPlannerImpl.routeKey(route.getPath(), methodsOf(route.getMethods())), route.getName());
		}
		return planner.plan(documentParser.parse(text), request, names, keys);
	}

	private static Route toRoute(OpenApiRouteItemDto item) {
		Route route = new Route();
		route.setName(item.name());
		route.setPath(item.path());
		route.setUri(item.uri());
		route.setEnabled(item.enabled());
		route.setMethods(item.methods().isEmpty() ? null
				: item.methods().stream().map(RouteMethod::name).collect(Collectors.joining(",")));
		route.setStripPrefix(item.stripPrefix());
		route.setPrefix(item.prefix() == null ? "" : item.prefix());
		return route;
	}

	private static List<RouteMethod> methodsOf(String stored) {
		if (stored == null || stored.isBlank()) {
			return List.of();
		}
		return Arrays.stream(stored.split(",")).map(String::trim)
				.filter(name -> Arrays.stream(RouteMethod.values()).anyMatch(method -> method.name().equals(name)))
				.map(RouteMethod::valueOf).toList();
	}
}
