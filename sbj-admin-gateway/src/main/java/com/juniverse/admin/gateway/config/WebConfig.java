package com.juniverse.admin.gateway.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.juniverse.admin.gateway.util.Constants;

import lombok.RequiredArgsConstructor;

/**
 * Web configuration: audits the changes made through the administration API and refreshes the
 * gateway after them.
 *
 * @author Java Universe
 */
@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

	/** The audit interceptor. */
	private final AuditInterceptor auditInterceptor;

	/** The interceptor that asks the gateway to drop its cached rules. */
	private final ConfigRefreshInterceptor configRefreshInterceptor;

	/**
	 * Registers the interceptors for the administration API.
	 *
	 * @param registry the registry
	 */
	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(auditInterceptor).addPathPatterns(Constants.API_BASE_PATH + "/**");
		registry.addInterceptor(configRefreshInterceptor).addPathPatterns(Constants.API_BASE_PATH + "/**");
	}
}
