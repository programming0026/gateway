package com.juniverse.gateway.listener;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.event.RefreshRoutesEvent;

import com.juniverse.gateway.service.CacheRefreshable;

/**
 * Tests for {@link ConfigRefreshListener}.
 */
public class ConfigRefreshListenerTest {

	@Test
	public void dropsEveryCacheWhenTheRoutesAreRefreshed() {
		CacheRefreshable first = mock(CacheRefreshable.class);
		CacheRefreshable second = mock(CacheRefreshable.class);

		new ConfigRefreshListener(List.of(first, second)).onRefresh(new RefreshRoutesEvent(this));

		verify(first).refresh();
		verify(second).refresh();
	}
}
