package com.juniverse.admin.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.juniverse.admin.gateway.util.Constants;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * OpenAPI (Swagger) description of the administration API.
 *
 * @author Java Universe
 */
@Configuration
public class OpenApiConfig {

	/**
	 * The OpenAPI document header and security scheme.
	 *
	 * @param version the application version
	 * @return the OpenAPI document
	 */
	@Bean
	public OpenAPI gatewayAdminOpenApi(@Value("${info.app.version:1.0.0}") String version) {
		return new OpenAPI()
				.info(new Info().title("Gateway Admin API").version(version)
						.description("Administration of the tables read by sbj-gateway: routes, IP range rules, "
								+ "rate limits, route security, API keys and required headers. "
								+ "Every call requires the administrator credentials (HTTP Basic). "
								+ "All dates and times are UTC."))
				.components(new Components().addSecuritySchemes(Constants.BASIC_AUTH_SCHEME,
						new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic")));
	}

}
