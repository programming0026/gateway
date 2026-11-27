package com.juniverse.admin.gateway.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.juniverse.admin.gateway.model.ApiKey;

/**
 * Repository of API keys.
 *
 * @author Java Universe
 */
public interface ApiKeyRepository extends JpaRepository<ApiKey, Long> {

	/**
	 * Finds the API keys of a route.
	 *
	 * @param routeName the route name
	 * @param pageable  the page request
	 * @return the page of API keys
	 */
	Page<ApiKey> findByRouteName(String routeName, Pageable pageable);

	/**
	 * Checks whether a route has API keys.
	 *
	 * @param routeName the route name
	 * @return {@code true} if there is at least one key
	 */
	boolean existsByRouteName(String routeName);

}
