package com.juniverse.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.r2dbc.config.EnableR2dbcAuditing;

/**
 * The Class GfbBasemxGatewayApplication.
 */
@SpringBootApplication
@EnableR2dbcAuditing
public class SbjGatewayApplication {


	/**
	 * The main method.
	 *
	 * @param args the arguments
	 */
	public static void main(String[] args) {
		SpringApplication.run(SbjGatewayApplication.class, args);
	}


}
