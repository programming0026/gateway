package com.juniverse.gateway.service;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.juniverse.gateway.dto.RouteSecurityConfigDto;
import com.juniverse.gateway.enums.AuthMode;
import com.juniverse.gateway.model.RouteSecurity;
import com.juniverse.gateway.repository.RouteSecurityRepository;
import com.juniverse.gateway.util.RefreshableCache;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * Default {@link RouteSecurityConfigService}. The active configurations are
 * loaded as a single snapshot cached for a short time, so the database is not
 * queried on every request and changes made by admin-gateway are applied
 * without restarting the gateway.
 *
 * @author Java Universe
 */
@Service
@Slf4j
public class RouteSecurityConfigServiceImpl implements RouteSecurityConfigService, CacheRefreshable {

	/** The configuration used by routes without an active row. */
	private final RouteSecurityConfigDto defaultConfig;

	/** Cached snapshot of the active configurations indexed by route name. */
	private final RefreshableCache<Map<String, RouteSecurityConfigDto>> cache;

	/** The cached snapshot (always the current cache). */
	private final Mono<Map<String, RouteSecurityConfigDto>> snapshot;

	/**
	 * Instantiates a new route security config service.
	 *
	 * @param routeSecurityRepository the route security repository
	 * @param defaultAuthMode         the authentication mode of routes without configuration
	 * @param cacheSeconds            the seconds the snapshot is cached
	 */
	public RouteSecurityConfigServiceImpl(RouteSecurityRepository routeSecurityRepository,
			@Value("${gateway.security.default-auth-mode:NONE}") AuthMode defaultAuthMode,
			@Value("${gateway.security.config-cache-seconds:30}") long cacheSeconds) {
		this.defaultConfig = new RouteSecurityConfigDto(defaultAuthMode, null, null);
		this.cache = new RefreshableCache<>(routeSecurityRepository.findAllByActiveTrue()
				.filter(this::isValid)
				.collectMap(RouteSecurity::getRouteName,
						security -> new RouteSecurityConfigDto(security.getAuthMode(), security.getJwtAlgorithm(),
								security.getJwtKey())),
				cacheSeconds);
		this.snapshot = cache.get();
	}

	/**
	 * Finds the authentication configuration of a route.
	 *
	 * @param routeName the route name
	 * @return the configuration
	 */
	@Override
	public Mono<RouteSecurityConfigDto> findByRoute(String routeName) {
		return snapshot.map(configs -> configs.getOrDefault(routeName, defaultConfig));
	}

	/**
	 * Checks that a stored configuration has a route name and a mode.
	 *
	 * @param security the stored configuration
	 * @return {@code true} if usable
	 */
	private boolean isValid(RouteSecurity security) {
		boolean valid = security.getRouteName() != null && security.getAuthMode() != null;
		if (!valid) {
			log.warn("Ignoring invalid route security with id {}", security.getId());
		}
		return valid;
	}


	/**
	 * Drops the cached snapshot; the next request loads it again.
	 */
	@Override
	public void refresh() {
		cache.invalidate();
	}
}
