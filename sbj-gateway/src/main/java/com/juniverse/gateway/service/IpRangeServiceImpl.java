package com.juniverse.gateway.service;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.juniverse.gateway.dto.CidrDto;
import com.juniverse.gateway.dto.IpScopeRulesDto;
import com.juniverse.gateway.enums.IpRuleType;
import com.juniverse.gateway.model.IpRangeRule;
import com.juniverse.gateway.repository.IpRangeRuleRepository;
import com.juniverse.gateway.util.CidrUtils;
import com.juniverse.gateway.util.Constants;
import com.juniverse.gateway.util.RefreshableCache;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * Default {@link IpRangeService}. The active rules are loaded as a single
 * snapshot cached for a short time, so changes made by admin-gateway are
 * applied without restarting the gateway (a change can take up to
 * {@code gateway.ip-range.cache-seconds} to apply).
 *
 * @author Java Universe
 */
@Service
@Slf4j
public class IpRangeServiceImpl implements IpRangeService, CacheRefreshable {

	/** Cached snapshot of the rules indexed by scope (route name or {@link Constants#GLOBAL_SCOPE}). */
	private final RefreshableCache<Map<String, IpScopeRulesDto>> cache;

	/** The cached snapshot (always the current cache). */
	private final Mono<Map<String, IpScopeRulesDto>> snapshot;

	/**
	 * Instantiates a new IP range service.
	 *
	 * @param ipRangeRuleRepository the IP range rule repository
	 * @param cacheSeconds          the seconds the snapshot is cached
	 */
	public IpRangeServiceImpl(IpRangeRuleRepository ipRangeRuleRepository,
			@Value("${gateway.ip-range.cache-seconds:30}") long cacheSeconds) {
		this.cache = new RefreshableCache<>(
				ipRangeRuleRepository.findAllByActiveTrue().collectList().map(this::buildSnapshot), cacheSeconds);
		this.snapshot = cache.get();
	}

	/**
	 * Checks whether the client IP address may consume the route.
	 *
	 * @param routeName the matched route name
	 * @param ipAddress the client IP address
	 * @return {@code true} if allowed
	 */
	@Override
	public Mono<Boolean> isAllowed(String routeName, String ipAddress) {
		return snapshot.map(rules -> evaluate(rules, routeName, ipAddress));
	}

	/**
	 * Evaluates the rules.
	 *
	 * @param rules     the rules by scope
	 * @param routeName the route name (may be null)
	 * @param ipAddress the client IP address (may be null)
	 * @return {@code true} if allowed
	 */
	private boolean evaluate(Map<String, IpScopeRulesDto> rules, String routeName, String ipAddress) {
		IpScopeRulesDto global = rules.getOrDefault(Constants.GLOBAL_SCOPE, IpScopeRulesDto.EMPTY);
		IpScopeRulesDto route = routeName == null ? IpScopeRulesDto.EMPTY
				: rules.getOrDefault(routeName, IpScopeRulesDto.EMPTY);

		List<CidrDto> deny = new ArrayList<>(global.deny());
		deny.addAll(route.deny());
		List<CidrDto> allow = route.allow().isEmpty() ? global.allow() : route.allow();
		if (deny.isEmpty() && allow.isEmpty()) {
			return true;
		}

		Optional<InetAddress> address = CidrUtils.parseIp(ipAddress);
		if (address.isEmpty()) {
			log.warn("Client IP address '{}' is not a valid IP literal and IP range rules apply; rejecting",
					ipAddress);
			return false;
		}
		if (deny.stream().anyMatch(cidr -> CidrUtils.contains(cidr, address.get()))) {
			return false;
		}
		return allow.isEmpty() || allow.stream().anyMatch(cidr -> CidrUtils.contains(cidr, address.get()));
	}

	/**
	 * Groups the stored rules by scope and parses their ranges. Invalid rows are skipped.
	 *
	 * @param rules the stored rules
	 * @return the rules by scope
	 */
	private Map<String, IpScopeRulesDto> buildSnapshot(List<IpRangeRule> rules) {
		Map<String, List<CidrDto>> allow = new HashMap<>();
		Map<String, List<CidrDto>> deny = new HashMap<>();
		for (IpRangeRule rule : rules) {
			Optional<CidrDto> cidr = CidrUtils.parseCidr(rule.getCidr());
			if (cidr.isEmpty() || rule.getRuleType() == null) {
				log.error("Ignoring invalid IP range rule with id {}", rule.getId());
				continue;
			}
			String scope = StringUtils.hasText(rule.getRouteName()) ? rule.getRouteName() : Constants.GLOBAL_SCOPE;
			Map<String, List<CidrDto>> target = rule.getRuleType() == IpRuleType.ALLOW ? allow : deny;
			target.computeIfAbsent(scope, key -> new ArrayList<>()).add(cidr.get());
		}

		Map<String, IpScopeRulesDto> snapshotByScope = new HashMap<>();
		allow.keySet().forEach(scope -> snapshotByScope.put(scope, scopeRules(allow, deny, scope)));
		deny.keySet().forEach(scope -> snapshotByScope.putIfAbsent(scope, scopeRules(allow, deny, scope)));
		return snapshotByScope;
	}

	/**
	 * Builds the immutable rules of a scope.
	 *
	 * @param allow the allowed ranges by scope
	 * @param deny  the denied ranges by scope
	 * @param scope the scope
	 * @return the rules
	 */
	private IpScopeRulesDto scopeRules(Map<String, List<CidrDto>> allow, Map<String, List<CidrDto>> deny,
			String scope) {
		return new IpScopeRulesDto(List.copyOf(allow.getOrDefault(scope, List.of())),
				List.copyOf(deny.getOrDefault(scope, List.of())));
	}


	/**
	 * Drops the cached snapshot; the next request loads it again.
	 */
	@Override
	public void refresh() {
		cache.invalidate();
	}
}
