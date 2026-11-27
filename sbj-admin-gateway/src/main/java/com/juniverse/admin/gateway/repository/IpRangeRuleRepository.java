package com.juniverse.admin.gateway.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.juniverse.admin.gateway.model.IpRangeRule;

/**
 * Repository of IP range rules.
 *
 * @author Java Universe
 */
public interface IpRangeRuleRepository extends JpaRepository<IpRangeRule, Long> {

	/**
	 * Finds the rules of a route.
	 *
	 * @param routeName the route name
	 * @param pageable  the page request
	 * @return the page of rules
	 */
	Page<IpRangeRule> findByRouteName(String routeName, Pageable pageable);

	/**
	 * Checks whether a route has rules.
	 *
	 * @param routeName the route name
	 * @return {@code true} if there is at least one rule
	 */
	boolean existsByRouteName(String routeName);

}
