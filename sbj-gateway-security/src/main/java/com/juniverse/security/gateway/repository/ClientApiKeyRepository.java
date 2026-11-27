package com.juniverse.security.gateway.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.juniverse.security.gateway.model.ClientApiKey;

/**
 * Repository of the ownership of the API keys.
 *
 * @author Java Universe
 */
public interface ClientApiKeyRepository extends JpaRepository<ClientApiKey, Long> {

	/**
	 * Finds the ownership record of an API key of a client.
	 *
	 * @param apiKeyId the API key id
	 * @param clientPk the client id
	 * @return the record, if the client owns the key
	 */
	Optional<ClientApiKey> findByApiKeyIdAndClientPk(Long apiKeyId, Long clientPk);

	/**
	 * Counts the API keys of a client.
	 *
	 * @param clientPk the client id
	 * @return the number of keys
	 */
	long countByClientPk(Long clientPk);

	/**
	 * Finds the ids of the API keys of a client.
	 *
	 * @param clientPk the client id
	 * @return the API key ids
	 */
	@Query("select c.apiKeyId from ClientApiKey c where c.clientPk = :clientPk")
	List<Long> findApiKeyIdsByClientPk(@Param("clientPk") Long clientPk);

}
