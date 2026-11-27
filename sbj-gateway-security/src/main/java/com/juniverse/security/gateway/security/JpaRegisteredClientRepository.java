package com.juniverse.security.gateway.security;

import java.time.Duration;
import java.util.Optional;

import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.OAuth2TokenFormat;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;

import com.juniverse.security.gateway.model.ClientApplication;
import com.juniverse.security.gateway.repository.ClientApplicationRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/**
 * Provides the OAuth2 clients to the authorization server from the {@code security_client} table.
 * Only active clients are visible, so deactivating a client makes it fail with
 * {@code invalid_client} right away. The clients are managed through the API, never through the
 * authorization server, so {@link #save(RegisteredClient)} is not supported.
 *
 * @author Java Universe
 */
@Repository
@RequiredArgsConstructor
public class JpaRegisteredClientRepository implements RegisteredClientRepository {

	/** The client repository. */
	private final ClientApplicationRepository clientRepository;

	@Override
	public void save(RegisteredClient registeredClient) {
		throw new UnsupportedOperationException("The clients are managed through /api/security/clients");
	}

	@Override
	public RegisteredClient findById(String id) {
		try {
			return clientRepository.findById(Long.valueOf(id)).filter(ClientApplication::isActive)
					.map(this::toRegisteredClient).orElse(null);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	@Override
	public RegisteredClient findByClientId(String clientId) {
		Optional<ClientApplication> client = clientRepository.findByClientIdAndActiveTrue(clientId);
		return client.map(this::toRegisteredClient).orElse(null);
	}

	/**
	 * Converts a stored client into the model of the authorization server: client_credentials only,
	 * authenticated with its secret, and self-contained (JWT) access tokens.
	 *
	 * @param client the stored client
	 * @return the registered client
	 */
	private RegisteredClient toRegisteredClient(ClientApplication client) {
		return RegisteredClient.withId(String.valueOf(client.getId()))
				.clientId(client.getClientId())
				.clientSecret(client.getSecretHash())
				.clientName(client.getClientName())
				.clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
				.clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST)
				.authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
				.tokenSettings(TokenSettings.builder()
						.accessTokenTimeToLive(Duration.ofSeconds(client.getAccessTokenTtlSeconds()))
						.accessTokenFormat(OAuth2TokenFormat.SELF_CONTAINED).build())
				.build();
	}

}
