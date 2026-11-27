package com.juniverse.admin.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * The Class SbjAdminGatewayApplication. Administration API of the gateway
 * tables (routes, IP rules, rate limits, route security, API keys and
 * required headers).
 *
 * @author Java Universe
 */
@SpringBootApplication
public class SbjAdminGatewayApplication {

	/**
	 * The main method.
	 *
	 * @param args the arguments
	 */
	public static void main(String[] args) {
		SpringApplication.run(SbjAdminGatewayApplication.class, args);
	}

}
