package com.juniverse.gateway.listener;

import java.util.List;

import org.springframework.cloud.gateway.event.RefreshRoutesEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.juniverse.gateway.service.CacheRefreshable;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Drops the cached rules (IP rules, rate limits, route security, required headers) when the routes are
 * refreshed. sbj-admin-gateway asks for that refresh after every change it commits, so a change takes
 * effect at once instead of when the cache expires. If the refresh never comes the caches still expire
 * by themselves.
 *
 * @author Java Universe
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ConfigRefreshListener {

	/** Every service that caches configuration. */
	private final List<CacheRefreshable> refreshables;

	/**
	 * Drops the caches.
	 *
	 * @param event the refresh event
	 */
	@EventListener(RefreshRoutesEvent.class)
	public void onRefresh(RefreshRoutesEvent event) {
		refreshables.forEach(CacheRefreshable::refresh);
		log.info("Dropped the cached configuration of {} services", refreshables.size());
	}
}
