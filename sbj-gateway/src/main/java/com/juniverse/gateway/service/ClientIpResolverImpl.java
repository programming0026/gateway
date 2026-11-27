package com.juniverse.gateway.service;

import java.net.InetSocketAddress;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;

import com.juniverse.gateway.util.Constants;

/**
 * Default {@link ClientIpResolver}. By default it uses the TCP remote address.
 * When {@code gateway.ip-filter.trust-forwarded-header=true} it uses the last
 * value of {@code X-Forwarded-For}, which is the one appended by the nearest
 * trusted proxy. Enable it only when the gateway is behind a proxy that
 * overwrites that header, otherwise clients could spoof their address.
 *
 * @author Java Universe
 */
@Component
public class ClientIpResolverImpl implements ClientIpResolver {

	/** Whether the X-Forwarded-For header is trusted. */
	private final boolean trustForwardedHeader;

	/**
	 * Instantiates a new client IP resolver.
	 *
	 * @param trustForwardedHeader whether the X-Forwarded-For header is trusted
	 */
	public ClientIpResolverImpl(
			@Value("${gateway.ip-filter.trust-forwarded-header:false}") boolean trustForwardedHeader) {
		this.trustForwardedHeader = trustForwardedHeader;
	}

	/**
	 * Resolves the client IP address.
	 *
	 * @param exchange the exchange
	 * @return the client IP address, or empty if it cannot be determined
	 */
	@Override
	public Optional<String> resolve(ServerWebExchange exchange) {
		if (trustForwardedHeader) {
			String header = exchange.getRequest().getHeaders().getFirst(Constants.X_FORWARDED_FOR_HEADER);
			if (StringUtils.hasText(header)) {
				String[] values = header.split(Constants.FORWARDED_FOR_SEPARATOR);
				return Optional.of(values[values.length - 1].trim());
			}
		}
		InetSocketAddress remoteAddress = exchange.getRequest().getRemoteAddress();
		if (remoteAddress == null || remoteAddress.getAddress() == null) {
			return Optional.empty();
		}
		return Optional.of(remoteAddress.getAddress().getHostAddress());
	}

}
