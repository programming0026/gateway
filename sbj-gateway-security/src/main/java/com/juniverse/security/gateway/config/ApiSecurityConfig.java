package com.juniverse.security.gateway.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.core.convert.converter.Converter;

import com.juniverse.security.gateway.security.ApiAccessDeniedHandler;
import com.juniverse.security.gateway.security.ApiAuthenticationEntryPoint;
import com.juniverse.security.gateway.security.LoginAttemptService;
import com.juniverse.security.gateway.security.LoginLockoutFilter;
import com.juniverse.security.gateway.security.SecurityErrorWriter;
import com.juniverse.security.gateway.util.Constants;

/**
 * Security of the REST API:
 * <ul>
 * <li>the client management ({@code /api/security/clients}) requires a user of the console (HTTP Basic,
 * role ADMIN or USER; see {@code DatabaseUserDetailsService});</li>
 * <li>the API keys of a client ({@code /api/security/api-keys}) require a valid access token issued
 * by this server (Bearer);</li>
 * <li>the public key, the health check and the API documentation are public;</li>
 * <li>anything else is denied.</li>
 * </ul>
 * The users are the ones of the console, stored in the database by sbj-admin-gateway.
 *
 * @author Java Universe
 */
@Configuration
@EnableWebSecurity
public class ApiSecurityConfig {

	/**
	 * Filter chain of the REST API.
	 *
	 * @param http              the HTTP security builder
	 * @param entryPoint        the entry point for failed authentications
	 * @param accessDenied      the handler for forbidden requests
	 * @param jwtDecoder        the decoder of the access tokens
	 * @param loginAttemptService the failed sign in attempts
	 * @param errorWriter       writes the error of a locked user name
	 * @return the filter chain
	 */
	@Bean
	@Order(Ordered.LOWEST_PRECEDENCE)
	public SecurityFilterChain apiFilterChain(HttpSecurity http, ApiAuthenticationEntryPoint entryPoint,
			ApiAccessDeniedHandler accessDenied, JwtDecoder jwtDecoder, LoginAttemptService loginAttemptService,
			SecurityErrorWriter errorWriter) {
		http.csrf(csrf -> csrf.disable())
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(auth -> auth
						.requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info", "/v3/api-docs",
								"/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**")
						.permitAll()
						.requestMatchers(HttpMethod.GET, Constants.PUBLIC_KEY_PATH, Constants.PUBLIC_KEY_PATH + ".pem")
						.permitAll()
						.requestMatchers(Constants.CLIENTS_PATH, Constants.CLIENTS_PATH + "/**")
						.hasAnyRole(Constants.ADMIN_ROLE, Constants.USER_ROLE)
						.requestMatchers(Constants.API_KEYS_PATH, Constants.API_KEYS_PATH + "/**")
						.hasRole(Constants.CLIENT_ROLE)
						.anyRequest().denyAll())
				.addFilterBefore(new LoginLockoutFilter(loginAttemptService, errorWriter), BasicAuthenticationFilter.class)
				.httpBasic(basic -> basic.authenticationEntryPoint(entryPoint))
				.oauth2ResourceServer(resource -> resource.authenticationEntryPoint(entryPoint)
						.accessDeniedHandler(accessDenied)
						.jwt(jwt -> jwt.decoder(jwtDecoder).jwtAuthenticationConverter(clientTokenConverter())))
				.exceptionHandling(handling -> handling.authenticationEntryPoint(entryPoint)
						.accessDeniedHandler(accessDenied));
		return http.build();
	}

	/**
	 * Every token issued by this server belongs to an OAuth2 client, so it gets the role CLIENT.
	 *
	 * @return the converter
	 */
	private Converter<Jwt, AbstractAuthenticationToken> clientTokenConverter() {
		return jwt -> new JwtAuthenticationToken(jwt,
				List.of(new SimpleGrantedAuthority("ROLE_" + Constants.CLIENT_ROLE)), jwt.getSubject());
	}

}
