package com.juniverse.security.gateway.model;

import java.time.LocalDateTime;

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
 * API key allowed to consume a route. It is a row of the {@code api_key} table that sbj-gateway
 * reads; only the SHA-256 hash is stored.
 *
 * @author Java Universe
 */
@Entity
@Table(name = "api_key")
@Getter
@Setter
@NoArgsConstructor
public class ApiKey extends AuditableEntity {

	/** The id. */
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "api_key_id")
	private Long id;

	/** The route name the key is valid for. */
	@Column(name = "route_name", nullable = false)
	private String routeName;

	/** The lowercase hexadecimal SHA-256 hash of the key. */
	@Column(name = "key_hash", nullable = false, updatable = false)
	private String keyHash;

	/** The expiration date and time in UTC (null: does not expire). */
	@Column(name = "expiration_datetime")
	private LocalDateTime expirationDatetime;

	/** Whether the key is active. */
	@Column(name = "active", nullable = false)
	private boolean active = true;

}
