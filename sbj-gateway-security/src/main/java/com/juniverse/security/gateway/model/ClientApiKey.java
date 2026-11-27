package com.juniverse.security.gateway.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Ownership of an API key: which client generated it. The shared {@code api_key} table has no
 * owner column, so it is kept here.
 *
 * @author Java Universe
 */
@Entity
@Table(name = "security_client_api_key")
@Getter
@Setter
@NoArgsConstructor
public class ClientApiKey extends AuditableEntity {

	/** The id. */
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
	private Long id;

	/** The id of the owner client. */
	@Column(name = "client_pk", nullable = false, updatable = false)
	private Long clientPk;

	/** The id of the API key (table api_key). */
	@Column(name = "api_key_id", nullable = false, updatable = false)
	private Long apiKeyId;

}
