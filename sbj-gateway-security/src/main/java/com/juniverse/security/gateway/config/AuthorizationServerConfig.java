package com.juniverse.security.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.oauth2.server.authorization.OAuth2AuthorizationServerConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.web.SecurityFilterChain;

import com.juniverse.security.gateway.security.ApiAuthenticationEntryPoint;
import com.juniverse.security.gateway.security.SigningKeyService;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;

/**
 * OAuth2 authorization server: the token endpoint ({@code /oauth2/token}), the JWK Set
 * ({@code /oauth2/jwks}) and the server metadata. Only the {@code client_credentials} grant is
 * enabled for the clients (see {@code JpaRegisteredClientRepository}), and the tokens are
 * self-contained JWTs signed with RS256.
 *
 * @author Java Universe
 */
@Configuration
public class AuthorizationServerConfig {

	/**
	 * Filter chain of the authorization server endpoints. It has the highest priority and only
	 * matches those endpoints.
	 *
	 * @param http       the HTTP security builder
	 * @param entryPoint the entry point for failed authentications
	 * @return the filter chain
	 * @throws Exception if the chain cannot be built
	 */
	@Bean
	@Order(Ordered.HIGHEST_PRECEDENCE)
	public SecurityFilterChain authorizationServerFilterChain(HttpSecurity http, ApiAuthenticationEntryPoint entryPoint)
			throws Exception {
		OAuth2AuthorizationServerConfigurer authorizationServer = new OAuth2AuthorizationServerConfigurer();
		http.securityMatcher(authorizationServer.getEndpointsMatcher())
				.with(authorizationServer, Customizer.withDefaults())
				.authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
				.csrf(csrf -> csrf.disable())
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.exceptionHandling(handling -> handling.authenticationEntryPoint(entryPoint));
		return http.build();
	}

	/**
	 * Settings of the authorization server: the issuer written in the {@code iss} claim.
	 *
	 * @param issuer the issuer URL
	 * @return the settings
	 */
	@Bean
	public AuthorizationServerSettings authorizationServerSettings(@Value("${security.issuer}") String issuer) {
		return AuthorizationServerSettings.builder().issuer(issuer).build();
	}

	/**
	 * Source of the keys that sign the tokens. The JWK Set endpoint publishes only the public part.
	 *
	 * @param signingKeyService the signing key service
	 * @return the JWK source
	 */
	@Bean
	public JWKSource<SecurityContext> jwkSource(SigningKeyService signingKeyService) {
		return new ImmutableJWKSet<>(new JWKSet(signingKeyService.signingKey()));
	}

	/**
	 * Decoder that verifies the access tokens that the clients send to the API: the signature, the
	 * expiration and the issuer.
	 *
	 * @param signingKeyService the signing key service
	 * @param issuer            the issuer URL
	 * @return the decoder
	 */
	@Bean
	public JwtDecoder jwtDecoder(SigningKeyService signingKeyService, @Value("${security.issuer}") String issuer) {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(signingKeyService.publicKey()).build();
		decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(issuer));
		return decoder;
	}

	/**
	 * Password encoder of the client secrets and the administrator password (the stored value keeps
	 * the prefix of the algorithm, bcrypt by default).
	 *
	 * @return the password encoder
	 */
	@Bean
	public PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

}
