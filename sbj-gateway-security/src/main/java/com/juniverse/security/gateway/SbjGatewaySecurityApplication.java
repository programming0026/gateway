package com.juniverse.security.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * The Class SbjGatewaySecurityApplication. Authorization server of the gateway: it issues the JWT
 * access tokens and the API keys that the gateway validates.
 *
 * @author Java Universe
 */
@SpringBootApplication
public class SbjGatewaySecurityApplication {

	/**
	 * The main method.
	 *
	 * @param args the arguments
	 */
	public static void main(String[] args) {
		SpringApplication.run(SbjGatewaySecurityApplication.class, args);
	}

}
