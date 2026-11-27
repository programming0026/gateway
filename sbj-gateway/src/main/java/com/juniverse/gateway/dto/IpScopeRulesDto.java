package com.juniverse.gateway.dto;

import java.util.List;

/**
 * IP range rules of one scope (global or a route).
 *
 * @param allow the allowed ranges
 * @param deny  the denied ranges
 * @author Java Universe
 */
public record IpScopeRulesDto(List<CidrDto> allow, List<CidrDto> deny) {

	/** Scope without rules. */
	public static final IpScopeRulesDto EMPTY = new IpScopeRulesDto(List.of(), List.of());

}
