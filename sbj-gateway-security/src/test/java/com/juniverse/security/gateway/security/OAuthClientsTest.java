package com.juniverse.security.gateway.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.settings.OAuth2TokenFormat;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;

import com.juniverse.security.gateway.model.ClientApplication;
import com.juniverse.security.gateway.repository.ClientApplicationRepository;

/**
 * Unit tests for {@link JpaRegisteredClientRepository} and {@link RoutesClaimTokenCustomizer}.
 */
public class OAuthClientsTest {

	private ClientApplicationRepository repository;

	@BeforeEach
	public void setUp() {
		repository = mock(ClientApplicationRepository.class);
	}

	private static ClientApplication client(boolean active, String... routes) {
		ClientApplication client = new ClientApplication();
		client.setId(7L);
		client.setClientId("billing");
		client.setClientName("Billing");
		client.setSecretHash("{bcrypt}hash");
		client.setAccessTokenTtlSeconds(900);
		client.setActive(active);
		client.setRoutes(new HashSet<>(List.of(routes)));
		return client;
	}

	private JwtEncodingContext contextOf(OAuth2TokenType tokenType) {
		RegisteredClient registered = new JpaRegisteredClientRepository(repository).findByClientId("billing");
		return JwtEncodingContext.with(JwsHeader.with(SignatureAlgorithm.RS256), JwtClaimsSet.builder())
				.registeredClient(registered).tokenType(tokenType).build();
	}

	@Test
	public void anActiveClientBecomesAClientCredentialsClientWithJwtTokens() {
		when(repository.findByClientIdAndActiveTrue("billing")).thenReturn(Optional.of(client(true, "a")));

		RegisteredClient registered = new JpaRegisteredClientRepository(repository).findByClientId("billing");

		assertEquals("billing", registered.getClientId());
		assertEquals("7", registered.getId());
		assertEquals("{bcrypt}hash", registered.getClientSecret());
		assertEquals(Set.of(AuthorizationGrantType.CLIENT_CREDENTIALS), registered.getAuthorizationGrantTypes());
		assertTrue(registered.getClientAuthenticationMethods().contains(ClientAuthenticationMethod.CLIENT_SECRET_BASIC));
		assertTrue(registered.getClientAuthenticationMethods().contains(ClientAuthenticationMethod.CLIENT_SECRET_POST));
		assertEquals(Duration.ofSeconds(900), registered.getTokenSettings().getAccessTokenTimeToLive());
		assertEquals(OAuth2TokenFormat.SELF_CONTAINED, registered.getTokenSettings().getAccessTokenFormat());
		assertTrue(registered.getScopes().isEmpty());
	}

	@Test
	public void anInactiveOrUnknownClientIsNotVisible() {
		when(repository.findByClientIdAndActiveTrue("billing")).thenReturn(Optional.empty());
		when(repository.findById(7L)).thenReturn(Optional.of(client(false, "a")));
		JpaRegisteredClientRepository clients = new JpaRegisteredClientRepository(repository);

		assertNull(clients.findByClientId("billing"));
		assertNull(clients.findById("7"));
		assertNull(clients.findById("not-a-number"));
	}

	@Test
	public void clientsCannotBeSavedThroughTheAuthorizationServer() {
		assertThrows(UnsupportedOperationException.class,
				() -> new JpaRegisteredClientRepository(repository).save(null));
	}

	@Test
	public void theAccessTokenCarriesTheRoutesOfTheClientSorted() {
		when(repository.findByClientIdAndActiveTrue("billing")).thenReturn(Optional.of(client(true, "zeta", "alpha")));
		JwtEncodingContext context = contextOf(OAuth2TokenType.ACCESS_TOKEN);

		new RoutesClaimTokenCustomizer(repository).customize(context);

		JwtClaimsSet claims = context.getClaims().subject("billing").build();
		assertEquals(List.of("alpha", "zeta"), claims.getClaimAsStringList("routes"));
	}

	@Test
	public void aClientWithoutRoutesGetsNoToken() {
		when(repository.findByClientIdAndActiveTrue("billing")).thenReturn(Optional.of(client(true, "a")));
		JwtEncodingContext context = contextOf(OAuth2TokenType.ACCESS_TOKEN);
		when(repository.findByClientIdAndActiveTrue("billing")).thenReturn(Optional.of(client(true)));

		OAuth2AuthenticationException ex = assertThrows(OAuth2AuthenticationException.class,
				() -> new RoutesClaimTokenCustomizer(repository).customize(context));

		assertEquals(OAuth2ErrorCodes.ACCESS_DENIED, ex.getError().getErrorCode());
	}

	@Test
	public void otherTokenTypesAreLeftAlone() {
		when(repository.findByClientIdAndActiveTrue("billing")).thenReturn(Optional.of(client(true)));
		JwtEncodingContext context = contextOf(new OAuth2TokenType("id_token"));

		new RoutesClaimTokenCustomizer(repository).customize(context);

		assertNull(context.getClaims().subject("x").build().getClaim("routes"));
	}

}
