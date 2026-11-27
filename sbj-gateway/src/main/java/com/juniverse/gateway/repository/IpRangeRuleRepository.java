package com.juniverse.gateway.repository;

import org.springframework.data.repository.Repository;

import com.juniverse.gateway.model.IpRangeRule;

import reactor.core.publisher.Flux;

/**
 * Read-only repository of IP range rules.
 *
 * @author Java Universe
 */
@org.springframework.stereotype.Repository
public interface IpRangeRuleRepository extends Repository<IpRangeRule, Long> {

	/**
	 * Finds all the active IP range rules.
	 *
	 * @return the active rules
	 */
	Flux<IpRangeRule> findAllByActiveTrue();

}
