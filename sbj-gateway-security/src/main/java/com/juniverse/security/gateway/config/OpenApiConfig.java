package com.juniverse.security.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.juniverse.security.gateway.util.Constants;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * OpenAPI (Swagger) description of the security API.
 *
 * @author Java Universe
 */
@Configuration
public class OpenApiConfig {

	/**
	 * The OpenAPI document header and security schemes.
	 *
	 * @param version the application version
	 * @return the OpenAPI document
	 */
	@Bean
	public OpenAPI gatewaySecurityOpenApi(@Value("${info.app.version:1.0.0}") String version) {
		return new OpenAPI()
				.info(new Info().title("Gateway Security API").version(version)
						.description("Authorization server of the gateway. Clients obtain RS256 JWT access tokens "
								+ "(POST /oauth2/token, client_credentials grant; JWK Set at GET /oauth2/jwks) and generate "
								+ "API keys for their routes. The administrator registers the clients. "
								+ "All dates and times are UTC."))
				.components(new Components()
						.addSecuritySchemes(Constants.BASIC_AUTH_SCHEME,
								new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic"))
						.addSecuritySchemes(Constants.BEARER_AUTH_SCHEME,
								new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
	}

}
