package com.juniverse.gateway.service;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.web.cors.CorsConfiguration;

import com.juniverse.gateway.model.CorsRule;
import com.juniverse.gateway.repository.CorsRuleRepository;
import com.juniverse.gateway.util.Constants;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * Default {@link CorsPolicyService}.
 *
 * @author Java Universe
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CorsPolicyServiceImpl implements CorsPolicyService {

	/** The CORS rule repository. */
	private final CorsRuleRepository corsRuleRepository;

	/**
	 * Loads the active CORS rules as route metadata.
	 *
	 * @return the metadata by route name
	 */
	@Override
	public Mono<Map<String, Map<String, Object>>> findAll() {
		return corsRuleRepository.findAllByActiveTrue().collectList().map(CorsPolicyServiceImpl::build)
				.onErrorResume(error -> {
					log.error("Unable to load the CORS rules; the routes are built without CORS policy", error);
					return Mono.just(Map.of());
				});
	}

	/**
	 * Builds the metadata of every rule, in the format Spring Cloud Gateway reads.
	 *
	 * @param rules the active rules
	 * @return the metadata by route name
	 */
	static Map<String, Map<String, Object>> build(List<CorsRule> rules) {
		Map<String, Map<String, Object>> result = new HashMap<>();
		for (CorsRule rule : rules) {
			List<String> origins = split(rule.getAllowedOrigins());
			if (origins.isEmpty()) {
				log.warn("Ignoring CORS rule with id {}: it has no origins", rule.getId());
				continue;
			}
			boolean credentials = Boolean.TRUE.equals(rule.getAllowCredentials());
			if (credentials && origins.contains("*")) {
				// Browsers reject credentials with any origin: do not allow them
				log.warn("CORS rule with id {} allows credentials for every origin; credentials are not allowed",
						rule.getId());
				credentials = false;
			}
			Map<String, Object> policy = new HashMap<>();
			policy.put("allowedOrigins", origins);
			policy.put("allowedMethods", split(rule.getAllowedMethods()));
			policy.put("allowedHeaders", split(rule.getAllowedHeaders()));
			policy.put("exposedHeaders", split(rule.getExposedHeaders()));
			policy.put("allowCredentials", credentials);
			policy.put("maxAge", rule.getMaxAgeSeconds() == null ? 3600L : Math.max(0L, rule.getMaxAgeSeconds()));
			String scope = rule.getRouteName() == null || rule.getRouteName().isBlank() ? Constants.GLOBAL_SCOPE
					: rule.getRouteName();
			result.put(scope, policy);
		}
		return result;
	}

	/**
	 * Converts the metadata of a policy into the Spring object, the same way Spring Cloud Gateway does for
	 * the first path of a route.
	 *
	 * @param policy the metadata built by {@link #build(List)}
	 * @return the CORS configuration
	 */
	@SuppressWarnings("unchecked")
	public static CorsConfiguration toConfiguration(Map<String, Object> policy) {
		CorsConfiguration config = new CorsConfiguration();
		config.setAllowedOrigins((List<String>) policy.get("allowedOrigins"));
		config.setAllowedMethods((List<String>) policy.get("allowedMethods"));
		config.setAllowedHeaders((List<String>) policy.get("allowedHeaders"));
		config.setExposedHeaders((List<String>) policy.get("exposedHeaders"));
		config.setAllowCredentials((Boolean) policy.get("allowCredentials"));
		config.setMaxAge((Long) policy.get("maxAge"));
		return config;
	}

	private static List<String> split(String value) {
		if (value == null || value.isBlank()) {
			return List.of();
		}
		return Arrays.stream(value.split(",")).map(String::trim).filter(item -> !item.isEmpty()).toList();
	}
}
