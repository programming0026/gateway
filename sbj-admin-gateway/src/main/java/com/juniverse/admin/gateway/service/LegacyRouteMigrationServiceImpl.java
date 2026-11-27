package com.juniverse.admin.gateway.service;

import java.util.Optional;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.juniverse.admin.gateway.dto.LegacyConversionDto;
import com.juniverse.admin.gateway.enums.RouteChangeType;
import com.juniverse.admin.gateway.event.RouteChangedEvent;
import com.juniverse.admin.gateway.model.Route;
import com.juniverse.admin.gateway.repository.RouteEndpointRepository;
import com.juniverse.admin.gateway.repository.RouteRepository;
import com.juniverse.admin.gateway.util.RouteEndpointUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Default {@link LegacyRouteMigrationService}. A route is converted only if its public path, rebuilt
 * from the prefix and the endpoints, is exactly the one it had: otherwise it is left as it was and a
 * warning is logged.
 *
 * @author Java Universe
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LegacyRouteMigrationServiceImpl implements LegacyRouteMigrationService {

	/** The route repository. */
	private final RouteRepository routeRepository;

	/** The route endpoint repository. */
	private final RouteEndpointRepository routeEndpointRepository;

	/** The endpoints of the routes. */
	private final RouteEndpointService routeEndpointService;

	/** The event publisher: one event asks the gateway to reload its routes. */
	private final ApplicationEventPublisher eventPublisher;

	/**
	 * Converts every route that has no endpoints.
	 *
	 * @return the number of routes converted
	 */
	@Override
	@Transactional
	public int migrate() {
		int converted = 0;
		for (Route route : routeRepository.findAll()) {
			if (routeEndpointRepository.existsByRouteName(route.getName())) {
				continue;
			}
			Optional<LegacyConversionDto> conversion = RouteEndpointUtils.convertLegacy(route.getPath(),
					route.getMethods(), route.getStripPrefix());
			if (conversion.isEmpty()) {
				continue;
			}
			LegacyConversionDto plan = conversion.get();
			String rebuilt = RouteEndpointUtils.joinPaths(plan.prefix(), plan.endpoints());
			if (!rebuilt.equals(String.join(",", route.getPath().split("\\s*,\\s*")))) {
				log.warn("The route {} was not converted to endpoints: its path could not be rebuilt exactly", route.getName());
				continue;
			}
			route.setPrefix(plan.prefix());
			route.setPath(rebuilt);
			route.setMethods(null);
			routeRepository.save(route);
			routeEndpointService.replace(null, route.getName(), plan.endpoints());
			converted++;
		}
		if (converted > 0) {
			eventPublisher.publishEvent(new RouteChangedEvent(null, RouteChangeType.UPDATED));
		}
		return converted;
	}
}
