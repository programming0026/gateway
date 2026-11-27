package com.juniverse.security.gateway.service;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.juniverse.security.gateway.exception.ServicioException;
import com.juniverse.security.gateway.repository.RouteRepository;
import com.juniverse.security.gateway.util.Constants;

import lombok.RequiredArgsConstructor;

/**
 * Default {@link RouteReferenceService}.
 *
 * @author Java Universe
 */
@Service
@RequiredArgsConstructor
public class RouteReferenceServiceImpl implements RouteReferenceService {

	/** The route repository. */
	private final RouteRepository routeRepository;

	/**
	 * Checks that every name is the name of an existing route.
	 *
	 * @param routeNames the route names
	 */
	@Override
	@Transactional(readOnly = true)
	public void requireExistingRoutes(Collection<String> routeNames) {
		if (routeNames.isEmpty()) {
			return;
		}
		Set<String> missing = new TreeSet<>(routeNames);
		missing.removeAll(new HashSet<>(routeRepository.findExistingNames(routeNames)));
		if (!missing.isEmpty()) {
			throw ServicioException.badRequest(String.format(Constants.ROUTES_DO_NOT_EXIST_FORMAT, missing));
		}
	}

}
