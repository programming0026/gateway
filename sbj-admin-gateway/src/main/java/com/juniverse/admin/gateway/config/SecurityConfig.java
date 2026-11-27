package com.juniverse.admin.gateway.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.util.StringUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.juniverse.admin.gateway.security.ApiAccessDeniedHandler;
import com.juniverse.admin.gateway.security.ApiAuthenticationEntryPoint;
import com.juniverse.admin.gateway.security.LoginAttemptService;
import com.juniverse.admin.gateway.security.LoginLockoutFilter;
import com.juniverse.admin.gateway.security.SecurityErrorWriter;
import com.juniverse.admin.gateway.util.Constants;

/**
 * Security of the administration API (HTTP Basic against the users of the database). Every endpoint
 * needs a signed in user (role ADMIN or USER) except the health check, the API documentation and the
 * password change, which proves the current password instead. Managing the users is for the role ADMIN
 * only. The first administrator is created from {@code admin.security.username} and
 * {@code admin.security.password} when there are no users (see {@code AdminUserBootstrapRunner}).
 *
 * @author Java Universe
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

	/** Role of the administrators. */
	private static final String ADMIN_ROLE = "ADMIN";

	/** Role of the other users. */
	private static final String USER_ROLE = "USER";

	/**
	 * Security filter chain.
	 *
	 * @param http the HTTP security builder
	 * @param authenticationEntryPoint the entry point for failed authentications
	 * @param accessDeniedHandler the handler for forbidden requests
	 * @param loginAttemptService the failed sign in attempts
	 * @param errorWriter writes the error of a locked user name
	 * @return the filter chain
	 */
	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http,
			ApiAuthenticationEntryPoint authenticationEntryPoint, ApiAccessDeniedHandler accessDeniedHandler,
			LoginAttemptService loginAttemptService, SecurityErrorWriter errorWriter) {
		http.csrf(csrf -> csrf.disable())
				.cors(Customizer.withDefaults())
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(auth -> auth
						.requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info",
								"/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**")
						.permitAll()
						.requestMatchers(HttpMethod.POST, Constants.CHANGE_PASSWORD_PATH).permitAll()
						.requestMatchers(HttpMethod.GET, Constants.CURRENT_USER_PATH)
						.hasAnyRole(ADMIN_ROLE, USER_ROLE)
						.requestMatchers(Constants.USERS_PATH, Constants.USERS_PATH + "/**").hasRole(ADMIN_ROLE)
						.anyRequest().hasAnyRole(ADMIN_ROLE, USER_ROLE))
				// A locked user name gets 429 before its password is checked
				.addFilterBefore(new LoginLockoutFilter(loginAttemptService, errorWriter), BasicAuthenticationFilter.class)
				.httpBasic(basic -> basic.authenticationEntryPoint(authenticationEntryPoint))
				.exceptionHandling(handling -> handling.authenticationEntryPoint(authenticationEntryPoint)
						.accessDeniedHandler(accessDeniedHandler));
		return http.build();
	}

	/**
	 * Password encoder. The hashes carry their algorithm ({@code {bcrypt}...}), which is also what
	 * sbj-gateway-security expects when it reads the same users.
	 *
	 * @return the delegating encoder (BCrypt by default)
	 */
	@Bean
	public PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	/**
	 * CORS configuration. Without {@code admin.cors.allowed-origins} no origin is allowed.
	 *
	 * @param allowedOrigins the allowed origins
	 * @return the CORS configuration source
	 */
	@Bean
	public CorsConfigurationSource corsConfigurationSource(
			@Value("${admin.cors.allowed-origins:}") List<String> allowedOrigins) {
		CorsConfiguration configuration = new CorsConfiguration();
		configuration.setAllowedOrigins(allowedOrigins.stream().filter(StringUtils::hasText).toList());
		configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
		configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", configuration);
		return source;
	}

}
