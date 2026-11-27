package com.juniverse.gateway.service;

/**
 * A service that caches configuration read from the database and can drop that cache.
 *
 * @author Java Universe
 */
public interface CacheRefreshable {

	/**
	 * Drops the cached configuration; the next request loads it again from the database.
	 */
	void refresh();
}
