package com.juniverse.security.gateway.model;

import java.util.HashSet;
import java.util.Set;

import com.juniverse.security.gateway.util.Constants;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * An OAuth2 client (a machine that asks for tokens with the client_credentials grant) and the
 * routes of the gateway it may use.
 *
 * @author Java Universe
 */
@Entity
@Table(name = "security_client")
@Getter
@Setter
@NoArgsConstructor
public class ClientApplication extends AuditableEntity {

	/** The id. */
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "client_pk")
	private Long id;

	/** The OAuth2 client id. */
	@Column(name = "client_id", nullable = false, updatable = false)
	private String clientId;

	/** The descriptive name. */
	@Column(name = "client_name", nullable = false)
	private String clientName;

	/** The encoded client secret (with the encoder prefix, e.g. bcrypt). */
	@Column(name = "secret_hash", nullable = false)
	private String secretHash;

	/** The lifetime of the access tokens, in seconds. */
	@Column(name = "access_token_ttl_seconds", nullable = false)
	private int accessTokenTtlSeconds = Constants.DEFAULT_TOKEN_TTL_SECONDS;

	/** Whether the client is active. */
	@Column(name = "active", nullable = false)
	private boolean active = true;

	/** The names of the routes the client may use. */
	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "security_client_route", joinColumns = @JoinColumn(name = "client_pk"))
	@Column(name = "route_name", nullable = false)
	private Set<String> routes = new HashSet<>();

}
