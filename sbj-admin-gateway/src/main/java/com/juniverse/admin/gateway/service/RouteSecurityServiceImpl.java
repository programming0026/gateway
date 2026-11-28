package com.juniverse.admin.gateway.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.dto.RouteSecurityDto;
import com.juniverse.admin.gateway.dto.RouteSecurityRequestDto;
import com.juniverse.admin.gateway.enums.AuthMode;
import com.juniverse.admin.gateway.enums.JwtAlgorithm;
import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.model.RouteSecurity;
import com.juniverse.admin.gateway.repository.RouteSecurityRepository;
import com.juniverse.admin.gateway.util.Constants;
import com.juniverse.admin.gateway.util.JwtKeyUtils;
import com.juniverse.admin.gateway.util.PageUtils;
import com.juniverse.admin.gateway.util.TextUtils;
import com.juniverse.admin.gateway.util.TimeUtils;

import lombok.RequiredArgsConstructor;

/**
 * Default {@link RouteSecurityService}. The JWT key is validated with the same
 * rules the gateway uses, never returned, and cleared when the mode does not
 * use JWT. The gateway applies the changes when its security cache expires.
 *
 * @author Java Universe
 */
@Service
@RequiredArgsConstructor
public class RouteSecurityServiceImpl implements RouteSecurityService {

	/** Description of the resource used in the messages. */
	private static final String RESOURCE = "security configuration";

	/** The route security repository. */
	private final RouteSecurityRepository routeSecurityRepository;

	/** The route reference service. */
	private final RouteReferenceService routeReferenceService;

	/** Encrypts the JWT keys before they are stored. */
	private final SecretCipher secretCipher;

	/**
	 * Finds a page of route security configurations.
	 *
	 * @param routeName the route to filter by
	 * @param page      the zero based page number
	 * @param size      the page size
	 * @return the page
	 */
	@Override
	@Transactional(readOnly = true)
	public PageDto<RouteSecurityDto> findAll(String routeName, int page, int size) {
		Pageable pageable = PageUtils.pageable(page, size);
		Page<RouteSecurity> result = StringUtils.hasText(routeName)
				? routeSecurityRepository.findByRouteName(routeName.trim(), pageable)
				: routeSecurityRepository.findAll(pageable);
		return PageUtils.toDto(result, this::toDto);
	}

	/**
	 * Finds a route security configuration.
	 *
	 * @param id the id
	 * @return the configuration
	 */
	@Override
	@Transactional(readOnly = true)
	public RouteSecurityDto findById(Long id) {
		return toDto(find(id));
	}

	/**
	 * Creates the security configuration of a route.
	 *
	 * @param request the data of the configuration
	 * @return the created configuration
	 */
	@Override
	@Transactional
	public RouteSecurityDto create(RouteSecurityRequestDto request) {
		String routeName = request.routeName().trim();
		routeReferenceService.requireExistingRoute(routeName);
		if (routeSecurityRepository.existsByRouteName(routeName)) {
			throw ServicioException.conflict(String.format(Constants.ROUTE_SETTING_EXISTS_FORMAT, routeName, RESOURCE));
		}
		RouteSecurity security = new RouteSecurity();
		apply(security, request);
		return toDto(routeSecurityRepository.save(security));
	}

	/**
	 * Updates a security configuration.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated configuration
	 */
	@Override
	@Transactional
	public RouteSecurityDto update(Long id, RouteSecurityRequestDto request) {
		RouteSecurity security = find(id);
		String routeName = request.routeName().trim();
		if (!security.getRouteName().equals(routeName)) {
			routeReferenceService.requireExistingRoute(routeName);
			if (routeSecurityRepository.existsByRouteNameAndIdNot(routeName, id)) {
				throw ServicioException
						.conflict(String.format(Constants.ROUTE_SETTING_EXISTS_FORMAT, routeName, RESOURCE));
			}
		}
		apply(security, request);
		return toDto(routeSecurityRepository.save(security));
	}

	/**
	 * Deletes a security configuration.
	 *
	 * @param id the id
	 */
	@Override
	@Transactional
	public void delete(Long id) {
		routeSecurityRepository.delete(find(id));
	}

	/**
	 * Finds a configuration or fails with a 404.
	 *
	 * @param id the id
	 * @return the configuration
	 */
	private RouteSecurity find(Long id) {
		return routeSecurityRepository.findById(id)
				.orElseThrow(() -> ServicioException.notFound(Constants.ROUTE_SECURITY_LABEL, id));
	}

	/**
	 * Copies the request into the entity applying the JWT rules.
	 *
	 * @param security the entity
	 * @param request  the request
	 */
	private void apply(RouteSecurity security, RouteSecurityRequestDto request) {
		security.setRouteName(request.routeName().trim());
		security.setAuthMode(request.authMode());
		if (request.authMode() == AuthMode.JWT || request.authMode() == AuthMode.API_KEY_OR_JWT) {
			applyJwtSettings(security, request);
		} else {
			security.setJwtAlgorithm(null);
			security.setJwtKey(null);
		}
		if (request.active() != null) {
			security.setActive(request.active());
		}
	}

	/**
	 * Validates and stores the JWT algorithm and key. The stored key is kept only
	 * if the request has none and the algorithm does not change.
	 *
	 * @param security the entity
	 * @param request  the request
	 */
	private void applyJwtSettings(RouteSecurity security, RouteSecurityRequestDto request) {
		JwtAlgorithm algorithm = request.jwtAlgorithm();
		if (algorithm == null) {
			throw ServicioException.badRequest(Constants.JWT_SETTINGS_REQUIRED_MESSAGE);
		}

		String key = TextUtils.blankToNull(request.jwtKey());
		if (key == null) {
			boolean canKeepStoredKey = security.getJwtKey() != null && security.getJwtAlgorithm() == algorithm;
			if (!canKeepStoredKey) {
				throw ServicioException.badRequest(Constants.JWT_SETTINGS_REQUIRED_MESSAGE);
			}
			key = security.getJwtKey();
		} else if (!JwtKeyUtils.isValid(algorithm, request.jwtKey())) {
			throw ServicioException.badRequest(algorithm == JwtAlgorithm.RS256 ? Constants.JWT_RS256_KEY_INVALID_MESSAGE
					: Constants.JWT_HS256_KEY_INVALID_MESSAGE);
		} else {
			// What is stored is the encrypted key: nobody who reads the database can use it
			key = secretCipher.encrypt(request.jwtKey());
		}
		security.setJwtAlgorithm(algorithm);
		security.setJwtKey(key);
	}

	/**
	 * Converts the entity into a DTO. The key is never included.
	 *
	 * @param security the entity
	 * @return the DTO
	 */
	private RouteSecurityDto toDto(RouteSecurity security) {
		return new RouteSecurityDto(security.getId(), security.getRouteName(), security.getAuthMode(),
				security.getJwtAlgorithm(), security.getJwtKey() != null, security.isActive(),
				TimeUtils.toInstant(security.getCreationDatetime()),
				TimeUtils.toInstant(security.getModificationDatetime()));
	}

}
