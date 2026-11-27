package com.juniverse.security.gateway.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.juniverse.security.gateway.model.ClientApplication;

/**
 * Repository of OAuth2 clients.
 *
 * @author Java Universe
 */
public interface ClientApplicationRepository extends JpaRepository<ClientApplication, Long> {

	/**
	 * Finds a client by its OAuth2 client id.
	 *
	 * @param clientId the client id
	 * @return the client, if any
	 */
	Optional<ClientApplication> findByClientId(String clientId);

	/**
	 * Finds an active client by its OAuth2 client id.
	 *
	 * @param clientId the client id
	 * @return the client, if it exists and is active
	 */
	Optional<ClientApplication> findByClientIdAndActiveTrue(String clientId);

	/**
	 * Checks whether a client id is already used.
	 *
	 * @param clientId the client id
	 * @return {@code true} if it is used
	 */
	boolean existsByClientId(String clientId);

}
