package com.juniverse.admin.gateway.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.juniverse.admin.gateway.model.CorsRule;

/**
 * Repository of CORS rules.
 *
 * @author Java Universe
 */
public interface CorsRuleRepository extends JpaRepository<CorsRule, Long> {

	/**
	 * Finds the rules of a route.
	 *
	 * @param routeName the route name
	 * @param pageable  the page request
	 * @return the page
	 */
	Page<CorsRule> findByRouteName(String routeName, Pageable pageable);

	/**
	 * Checks whether a route has a rule.
	 *
	 * @param routeName the route name
	 * @return true if it has one
	 */
	boolean existsByRouteName(String routeName);

	/**
	 * Checks whether another rule (different id) belongs to the route.
	 *
	 * @param routeName the route name
	 * @param id        the id to exclude
	 * @return true if another rule belongs to the route
	 */
	boolean existsByRouteNameAndIdNot(String routeName, Long id);

	/**
	 * Checks whether the rule for every route exists.
	 *
	 * @return true if it exists
	 */
	boolean existsByRouteNameIsNull();

	/**
	 * Checks whether another rule for every route exists.
	 *
	 * @param id the id to exclude
	 * @return true if another global rule exists
	 */
	boolean existsByRouteNameIsNullAndIdNot(Long id);
}
