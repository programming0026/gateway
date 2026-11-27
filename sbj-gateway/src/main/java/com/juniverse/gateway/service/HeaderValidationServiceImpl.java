package com.juniverse.gateway.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;

import com.juniverse.gateway.dto.RequiredHeaderDto;
import com.juniverse.gateway.exception.ServicioException;
import com.juniverse.gateway.model.RequiredHeader;
import com.juniverse.gateway.repository.RequiredHeaderRepository;
import com.juniverse.gateway.util.Constants;
import com.juniverse.gateway.util.RefreshableCache;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * Default {@link HeaderValidationService}. The active rules are loaded as a
 * single snapshot cached for a short time. If the rules cannot be loaded the
 * request is rejected (fail closed). A rule with an invalid regular expression
 * is still enforced as "header must be present".
 *
 * @author Java Universe
 */
@Service
@Slf4j
public class HeaderValidationServiceImpl implements HeaderValidationService, CacheRefreshable {

	/** Cached snapshot of the rules indexed by scope (route name or {@link Constants#GLOBAL_SCOPE}). */
	private final RefreshableCache<Map<String, List<RequiredHeaderDto>>> cache;

	/** The cached snapshot (always the current cache). */
	private final Mono<Map<String, List<RequiredHeaderDto>>> snapshot;

	/**
	 * Instantiates a new header validation service.
	 *
	 * @param requiredHeaderRepository the required header repository
	 * @param cacheSeconds             the seconds the snapshot is cached
	 */
	public HeaderValidationServiceImpl(RequiredHeaderRepository requiredHeaderRepository,
			@Value("${gateway.header-validation.cache-seconds:30}") long cacheSeconds) {
		this.cache = new RefreshableCache<>(
				requiredHeaderRepository.findAllByActiveTrue().collectList().map(this::buildSnapshot), cacheSeconds);
		this.snapshot = cache.get();
	}

	/**
	 * Validates the required headers.
	 *
	 * @param exchange  the exchange
	 * @param routeName the matched route name
	 * @return an empty Mono if the request is valid
	 */
	@Override
	public Mono<Void> validate(ServerWebExchange exchange, String routeName) {
		return snapshot
				.onErrorMap(error -> {
					log.error("Error loading the required headers of route {}", routeName, error);
					return new ServicioException(Constants.HEADER_VALIDATION_ERROR_MESSAGE,
							HttpStatus.SERVICE_UNAVAILABLE, error);
				})
				.flatMap(rules -> {
					List<RequiredHeaderDto> applicable = new ArrayList<>(
							rules.getOrDefault(Constants.GLOBAL_SCOPE, List.of()));
					applicable.addAll(rules.getOrDefault(routeName, List.of()));
					for (RequiredHeaderDto rule : applicable) {
						ServicioException error = check(exchange, rule);
						if (error != null) {
							return Mono.<Void>error(error);
						}
					}
					return Mono.<Void>empty();
				});
	}

	/**
	 * Checks one requirement.
	 *
	 * @param exchange the exchange
	 * @param rule     the requirement
	 * @return the exception to throw, or null if the request satisfies it
	 */
	private ServicioException check(ServerWebExchange exchange, RequiredHeaderDto rule) {
		String value = exchange.getRequest().getHeaders().getFirst(rule.headerName());
		if (!StringUtils.hasText(value)) {
			return new ServicioException(String.format(Constants.HEADER_MISSING_MESSAGE_FORMAT, rule.headerName()),
					HttpStatus.BAD_REQUEST);
		}
		if (rule.valuePattern() != null && (value.length() > Constants.HEADER_VALUE_MAX_LENGTH
				|| !rule.valuePattern().matcher(value).matches())) {
			return new ServicioException(String.format(Constants.HEADER_INVALID_MESSAGE_FORMAT, rule.headerName()),
					HttpStatus.BAD_REQUEST);
		}
		return null;
	}

	/**
	 * Groups the stored rules by scope. Rows without a header name are skipped.
	 *
	 * @param rules the stored rules
	 * @return the rules by scope
	 */
	private Map<String, List<RequiredHeaderDto>> buildSnapshot(List<RequiredHeader> rules) {
		Map<String, List<RequiredHeaderDto>> byScope = new HashMap<>();
		for (RequiredHeader rule : rules) {
			if (!StringUtils.hasText(rule.getHeaderName())) {
				log.error("Ignoring required header rule with id {}: it has no header name", rule.getId());
				continue;
			}
			String scope = StringUtils.hasText(rule.getRouteName()) ? rule.getRouteName() : Constants.GLOBAL_SCOPE;
			byScope.computeIfAbsent(scope, key -> new ArrayList<>())
					.add(new RequiredHeaderDto(rule.getHeaderName().trim(), compile(rule)));
		}
		byScope.replaceAll((scope, list) -> List.copyOf(list));
		return byScope;
	}

	/**
	 * Compiles the value pattern of a rule.
	 *
	 * @param rule the stored rule
	 * @return the pattern, or null if there is none or it is invalid
	 */
	private Pattern compile(RequiredHeader rule) {
		if (!StringUtils.hasText(rule.getValuePattern())) {
			return null;
		}
		try {
			return Pattern.compile(rule.getValuePattern());
		} catch (PatternSyntaxException e) {
			log.error("Invalid value pattern in required header rule {}; only its presence will be enforced",
					rule.getId(), e);
			return null;
		}
	}


	/**
	 * Drops the cached snapshot; the next request loads it again.
	 */
	@Override
	public void refresh() {
		cache.invalidate();
	}
}
