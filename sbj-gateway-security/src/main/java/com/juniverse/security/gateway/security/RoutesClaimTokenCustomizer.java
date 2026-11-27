package com.juniverse.security.gateway.security;

import java.util.List;
import java.util.Set;

import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;
import org.springframework.stereotype.Component;

import com.juniverse.security.gateway.model.ClientApplication;
import com.juniverse.security.gateway.repository.ClientApplicationRepository;
import com.juniverse.security.gateway.util.Constants;

import lombok.RequiredArgsConstructor;

/**
 * Adds the {@code routes} claim to the access tokens: the names of the gateway routes the client
 * may use. The gateway rejects the token on any other route. A client without routes gets no
 * token, because a token without the claim would be accepted by every route that trusts this
 * server's key.
 *
 * @author Java Universe
 */
@Component
@RequiredArgsConstructor
public class RoutesClaimTokenCustomizer implements OAuth2TokenCustomizer<JwtEncodingContext> {

	/** The client repository. */
	private final ClientApplicationRepository clientRepository;

	/**
	 * Customizes the claims of an access token.
	 *
	 * @param context the encoding context
	 */
	@Override
	public void customize(JwtEncodingContext context) {
		if (!OAuth2TokenType.ACCESS_TOKEN.equals(context.getTokenType())) {
			return;
		}
		Set<String> routes = clientRepository.findByClientIdAndActiveTrue(context.getRegisteredClient().getClientId())
				.map(ClientApplication::getRoutes).orElse(Set.of());
		if (routes.isEmpty()) {
			throw new OAuth2AuthenticationException(
					new OAuth2Error(OAuth2ErrorCodes.ACCESS_DENIED, Constants.CLIENT_WITHOUT_ROUTES_MESSAGE, null));
		}
		List<String> sorted = routes.stream().sorted().toList();
		context.getClaims().claim(Constants.ROUTES_CLAIM, sorted);
	}

}
