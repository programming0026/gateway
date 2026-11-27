package com.juniverse.gateway.repository;

import org.springframework.data.repository.Repository;

import com.juniverse.gateway.model.CorsRule;

import reactor.core.publisher.Flux;

/**
 * Read-only repository of CORS rules.
 *
 * @author Java Universe
 */
@org.springframework.stereotype.Repository
public interface CorsRuleRepository extends Repository<CorsRule, Long> {

	/**
	 * Finds all the active rules.
	 *
	 * @return the active rules
	 */
	Flux<CorsRule> findAllByActiveTrue();
}
