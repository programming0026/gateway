package com.juniverse.security.gateway.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.juniverse.security.gateway.model.SigningKey;

/**
 * Repository of signing keys.
 *
 * @author Java Universe
 */
public interface SigningKeyRepository extends JpaRepository<SigningKey, String> {

	/**
	 * Finds the newest active signing key.
	 *
	 * @return the key, if there is one
	 */
	Optional<SigningKey> findFirstByActiveTrueOrderByCreationDatetimeDesc();

}
