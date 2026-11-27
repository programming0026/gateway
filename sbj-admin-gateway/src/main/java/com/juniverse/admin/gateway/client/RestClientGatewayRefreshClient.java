package com.juniverse.admin.gateway.client;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import lombok.extern.slf4j.Slf4j;

/**
 * {@link GatewayRefreshClient} that posts to the gateway actuator
 * ({@code admin.gateway.refresh-url}). The calls have short timeouts so a slow
 * gateway never blocks the administration API for long.
 *
 * @author Java Universe
 */
@Component
@Slf4j
public class RestClientGatewayRefreshClient implements GatewayRefreshClient {

	/** Seconds to wait for the connection. */
	private static final long CONNECT_TIMEOUT_SECONDS = 3;

	/** Seconds to wait for the response. */
	private static final long READ_TIMEOUT_SECONDS = 5;

	/** The refresh URL (blank: disabled). */
	private final String refreshUrl;

	/** The HTTP client. */
	private final RestClient restClient;

	/**
	 * Instantiates a new gateway refresh client.
	 *
	 * @param refreshUrl the gateway refresh URL (blank: disabled)
	 */
	public RestClientGatewayRefreshClient(@Value("${admin.gateway.refresh-url:}") String refreshUrl) {
		this.refreshUrl = refreshUrl;
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
				HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS)).build());
		requestFactory.setReadTimeout(Duration.ofSeconds(READ_TIMEOUT_SECONDS));
		this.restClient = RestClient.builder().requestFactory(requestFactory).build();
	}

	/**
	 * Requests a routes refresh.
	 */
	@Override
	public void refreshRoutes() {
		if (!StringUtils.hasText(refreshUrl)) {
			log.debug("No gateway refresh URL configured; the gateway will not be notified");
			return;
		}
		restClient.post().uri(refreshUrl).retrieve().toBodilessEntity();
		log.info("The gateway was asked to refresh its routes");
	}

}
