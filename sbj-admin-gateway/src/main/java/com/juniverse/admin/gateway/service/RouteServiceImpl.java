package com.juniverse.admin.gateway.service;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.juniverse.admin.gateway.enums.RouteMethod;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.dto.RouteEndpointDto;
import com.juniverse.admin.gateway.dto.RouteEndpointRequestDto;
import com.juniverse.admin.gateway.dto.RouteDto;
import com.juniverse.admin.gateway.dto.RouteRequestDto;
import com.juniverse.admin.gateway.enums.RouteChangeType;
import com.juniverse.admin.gateway.event.RouteChangedEvent;
import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.model.Route;
import com.juniverse.admin.gateway.repository.RouteRepository;
import com.juniverse.admin.gateway.util.Constants;
import com.juniverse.admin.gateway.util.PageUtils;
import com.juniverse.admin.gateway.util.RouteEndpointUtils;
import com.juniverse.admin.gateway.util.TimeUtils;

import lombok.RequiredArgsConstructor;

/**
 * Default {@link RouteService}. Every change publishes a
 * {@link RouteChangedEvent}, handled after the commit, so the gateway reloads
 * its routes.
 *
 * @author Java Universe
 */
@Service
@RequiredArgsConstructor
public class RouteServiceImpl implements RouteService {

	/** The route repository. */
	private final RouteRepository routeRepository;

	/** The route reference service. */
	private final RouteReferenceService routeReferenceService;

	/** The endpoints of the routes. */
	private final RouteEndpointService routeEndpointService;

	/** The event publisher. */
	private final ApplicationEventPublisher eventPublisher;

	/**
	 * Finds a page of routes.
	 *
	 * @param page the zero based page number
	 * @param size the page size
	 * @return the page
	 */
	@Override
	@Transactional(readOnly = true)
	public PageDto<RouteDto> findAll(int page, int size) {
		Page<Route> result = routeRepository.findAll(PageUtils.pageable(page, size));
		Map<String, List<RouteEndpointDto>> endpoints = routeEndpointService
				.findByRoutes(result.getContent().stream().map(Route::getName).toList());
		return PageUtils.toDto(result, route -> toDto(route, endpoints.getOrDefault(route.getName(), List.of())));
	}

	/**
	 * Finds a route.
	 *
	 * @param id the id
	 * @return the route
	 */
	@Override
	@Transactional(readOnly = true)
	public RouteDto findById(Long id) {
		Route route = find(id);
		return toDto(route, routeEndpointService.findByRoutes(List.of(route.getName())).getOrDefault(route.getName(), List.of()));
	}

	/**
	 * Creates a route.
	 *
	 * @param request the data of the route
	 * @return the created route
	 */
	@Override
	@Transactional
	public RouteDto create(RouteRequestDto request) {
		String name = request.name().trim();
		if (routeRepository.existsByName(name)) {
			throw ServicioException.conflict(String.format(Constants.ROUTE_NAME_EXISTS_FORMAT, name));
		}
		Route route = new Route();
		apply(route, request);
		Route saved = routeRepository.save(route);
		List<RouteEndpointDto> endpoints = routeEndpointService.replace(null, saved.getName(), endpointsOf(request));
		eventPublisher.publishEvent(new RouteChangedEvent(saved.getId(), RouteChangeType.CREATED));
		return toDto(saved, endpoints);
	}

	/**
	 * Updates a route.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated route
	 */
	@Override
	@Transactional
	public RouteDto update(Long id, RouteRequestDto request) {
		Route route = find(id);
		String newName = request.name().trim();
		if (!route.getName().equals(newName)) {
			if (routeRepository.existsByNameAndIdNot(newName, id)) {
				throw ServicioException.conflict(String.format(Constants.ROUTE_NAME_EXISTS_FORMAT, newName));
			}
			if (routeReferenceService.isReferenced(route.getName())) {
				throw ServicioException.conflict(String.format(Constants.ROUTE_IN_USE_FORMAT, route.getName()));
			}
		}
		String previousName = route.getName();
		apply(route, request);
		Route saved = routeRepository.save(route);
		List<RouteEndpointDto> endpoints = routeEndpointService.replace(previousName, saved.getName(), endpointsOf(request));
		eventPublisher.publishEvent(new RouteChangedEvent(saved.getId(), RouteChangeType.UPDATED));
		return toDto(saved, endpoints);
	}

	/**
	 * Deletes a route.
	 *
	 * @param id the id
	 */
	@Override
	@Transactional
	public void delete(Long id) {
		Route route = find(id);
		if (routeReferenceService.isReferenced(route.getName())) {
			throw ServicioException.conflict(String.format(Constants.ROUTE_IN_USE_FORMAT, route.getName()));
		}
		routeEndpointService.deleteByRoute(route.getName());
		routeRepository.delete(route);
		eventPublisher.publishEvent(new RouteChangedEvent(id, RouteChangeType.DELETED));
	}

	/**
	 * Finds a route or fails with a 404.
	 *
	 * @param id the id
	 * @return the route
	 */
	private Route find(Long id) {
		return routeRepository.findById(id).orElseThrow(() -> ServicioException.notFound(Constants.ROUTE_LABEL, id));
	}

	/**
	 * Copies the request into the entity.
	 *
	 * @param route   the entity
	 * @param request the request
	 */
	private void apply(Route route, RouteRequestDto request) {
		route.setName(request.name().trim());
		route.setUri(request.uri().trim());
		route.setEnabled(request.enabled() == null || request.enabled());
		route.setResponseTimeoutMs(request.responseTimeoutMs());
		route.setRetries(request.retries() == null ? 0 : request.retries());
		route.setCircuitBreakerEnabled(Boolean.TRUE.equals(request.circuitBreakerEnabled()));
		route.setTargetPrefix(RouteEndpointUtils.normalizePrefix(request.targetPrefix()));
		List<RouteEndpointRequestDto> endpoints = endpointsOf(request);
		if (endpoints.isEmpty()) {
			// A route with only a path and methods, as routes were before the endpoints existed
			route.setPrefix("");
			route.setPath(request.path().trim());
			route.setMethods(joinMethods(request.methods()));
			route.setStripPrefix(request.stripPrefix() == null ? 0 : request.stripPrefix());
			return;
		}
		// The route exposes its endpoints: its path is the public path of all of them and the methods are theirs
		String prefix = RouteEndpointUtils.normalizePrefix(request.prefix());
		RouteEndpointUtils.requireNoDuplicates(endpoints);
		route.setPrefix(prefix);
		route.setPath(RouteEndpointUtils.joinPaths(prefix, endpoints));
		route.setMethods(null);
		route.setStripPrefix(request.stripPrefix() != null ? request.stripPrefix() : RouteEndpointUtils.segments(prefix));
	}

	private static List<RouteEndpointRequestDto> endpointsOf(RouteRequestDto request) {
		return request.endpoints() == null ? List.of() : request.endpoints();
	}

	/**
	 * Converts the entity into a DTO.
	 *
	 * @param route     the entity
	 * @param endpoints its endpoints
	 * @return the DTO
	 */
	private RouteDto toDto(Route route, List<RouteEndpointDto> endpoints) {
		return new RouteDto(route.getId(), route.getName(), route.getPath(), route.getUri(),
				route.isEnabled(), splitMethods(route.getMethods()), route.getStripPrefix(),
				route.getResponseTimeoutMs(), route.getRetries(), route.isCircuitBreakerEnabled(), route.getPrefix(), route.getTargetPrefix(), endpoints,
				TimeUtils.toInstant(route.getCreationDatetime()),
				TimeUtils.toInstant(route.getModificationDatetime()));
	}


	/**
	 * Stores the methods as a comma separated text (without repetitions); empty = all.
	 *
	 * @param methods the methods, may be null
	 * @return the text, or null when there is no restriction
	 */
	private static String joinMethods(List<RouteMethod> methods) {
		if (methods == null || methods.isEmpty()) {
			return null;
		}
		return methods.stream().distinct().map(RouteMethod::name).collect(Collectors.joining(","));
	}

	/**
	 * Reads the stored methods; unknown names are ignored.
	 *
	 * @param methods the stored text, may be null
	 * @return the methods, empty when there is no restriction
	 */
	private static List<RouteMethod> splitMethods(String methods) {
		if (methods == null || methods.isBlank()) {
			return List.of();
		}
		return Arrays.stream(methods.split(",")).map(String::trim).filter(RouteServiceImpl::isMethod)
				.map(RouteMethod::valueOf).toList();
	}

	private static boolean isMethod(String name) {
		return Arrays.stream(RouteMethod.values()).anyMatch(method -> method.name().equals(name));
	}
}
