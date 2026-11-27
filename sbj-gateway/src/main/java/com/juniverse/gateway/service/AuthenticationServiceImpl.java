package com.juniverse.gateway.service;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;

import com.juniverse.gateway.dto.RouteSecurityConfigDto;
import com.juniverse.gateway.enums.AuthMode;
import com.juniverse.gateway.exception.ServicioException;
import com.juniverse.gateway.util.Constants;
import com.juniverse.gateway.util.IdentityUtils;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * Default {@link AuthenticationService}. In {@code API_KEY_OR_JWT} mode the API
 * key is used when the {@code X-API-Key} header is present, otherwise the
 * {@code Authorization: Bearer} JWT is used; there is no fallback between them.
 * If the configuration or the credentials cannot be checked the request is
 * rejected (fail closed).
 *
 * @author Java Universe
 */
@Service
@AllArgsConstructor
@Slf4j
public class AuthenticationServiceImpl implements AuthenticationService {

	/** The route security config service. */
	private final RouteSecurityConfigService routeSecurityConfigService;

	/** The API key service. */
	private final ApiKeyService apiKeyService;

	/** The JWT validator. */
	private final JwtValidator jwtValidator;

	/**
	 * Authenticates the request.
	 *
	 * @param exchange  the exchange
	 * @param routeName the matched route name
	 * @return an empty Mono if the request may continue
	 */
	@Override
	public Mono<Void> authenticate(ServerWebExchange exchange, String routeName) {
		return authenticate(exchange, routeName, null);
	}

	/**
	 * Authenticates the request, with the mode of an endpoint when it has one.
	 *
	 * @param exchange  the exchange
	 * @param routeName the matched route name
	 * @param override  the mode of the endpoint, or null
	 * @return an empty Mono if the request may continue
	 */
	@Override
	public Mono<Void> authenticate(ServerWebExchange exchange, String routeName, AuthMode override) {
		return routeSecurityConfigService.findByRoute(routeName)
				.onErrorMap(error -> validationError("Error loading the security of route " + routeName, error))
				.map(found -> override == null ? found
						: new RouteSecurityConfigDto(override, found.jwtAlgorithm(), found.jwtKey()))
				.flatMap(config -> switch (config.authMode()) {
				case NONE -> Mono.<Void>empty();
				case API_KEY -> authenticateApiKey(exchange, routeName);
				case JWT -> authenticateJwt(exchange, config, routeName);
				case API_KEY_OR_JWT -> exchange.getRequest().getHeaders().containsHeader(Constants.API_KEY_HEADER)
						? authenticateApiKey(exchange, routeName)
						: authenticateJwt(exchange, config, routeName);
				});
	}

	/**
	 * Authenticates with the API key header.
	 *
	 * @param exchange  the exchange
	 * @param routeName the route name
	 * @return an empty Mono if the key is valid
	 */
	private Mono<Void> authenticateApiKey(ServerWebExchange exchange, String routeName) {
		String apiKey = exchange.getRequest().getHeaders().getFirst(Constants.API_KEY_HEADER);
		if (!StringUtils.hasText(apiKey)) {
			return Mono.error(unauthorized(Constants.AUTHENTICATION_REQUIRED_MESSAGE));
		}
		return apiKeyService.isValid(routeName, apiKey.trim())
				.onErrorMap(error -> validationError("Error validating the API key for route " + routeName, error))
				.flatMap(valid -> {
					if (!Boolean.TRUE.equals(valid)) {
						return Mono.<Void>error(unauthorized(Constants.API_KEY_INVALID_MESSAGE));
					}
					exchange.getAttributes().put(Constants.IDENTITY_ATTRIBUTE, IdentityUtils.ofApiKey(apiKey.trim()));
					return Mono.<Void>empty();
				});
	}

	/**
	 * Authenticates with the Bearer JWT.
	 *
	 * @param exchange the exchange
	 * @param config   the route configuration
	 * @param routeName the matched route name
	 * @return an empty Mono if the JWT is valid
	 */
	private Mono<Void> authenticateJwt(ServerWebExchange exchange, RouteSecurityConfigDto config, String routeName) {
		String authorization = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
		if (!StringUtils.hasText(authorization)
				|| !authorization.regionMatches(true, 0, Constants.BEARER_PREFIX, 0, Constants.BEARER_PREFIX.length())) {
			return Mono.error(unauthorized(Constants.AUTHENTICATION_REQUIRED_MESSAGE));
		}
		String token = authorization.substring(Constants.BEARER_PREFIX.length()).trim();
		if (token.isEmpty()) {
			return Mono.error(unauthorized(Constants.AUTHENTICATION_REQUIRED_MESSAGE));
		}
		return Mono.fromRunnable(() -> {
			jwtValidator.validate(token, config, routeName);
			String identity = IdentityUtils.ofJwt(token);
			if (identity != null) {
				exchange.getAttributes().put(Constants.IDENTITY_ATTRIBUTE, identity);
			}
		});
	}

	/**
	 * Builds a 401 exception.
	 *
	 * @param message the message
	 * @return the exception
	 */
	private ServicioException unauthorized(String message) {
		return new ServicioException(message, HttpStatus.UNAUTHORIZED);
	}

	/**
	 * Logs and wraps an infrastructure failure into a 503 exception.
	 *
	 * @param logMessage the message to log
	 * @param error      the cause
	 * @return the exception
	 */
	private ServicioException validationError(String logMessage, Throwable error) {
		log.error(logMessage, error);
		return new ServicioException(Constants.AUTH_VALIDATION_ERROR_MESSAGE, HttpStatus.SERVICE_UNAVAILABLE, error);
	}

}
