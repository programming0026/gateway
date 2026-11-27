package com.juniverse.security.gateway.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * A user of the web console. It is only read, to authenticate the administrators of this server; the
 * users are managed by sbj-admin-gateway.
 *
 * @author Java Universe
 */
@Entity
@Table(name = "admin_user")
@Getter
@NoArgsConstructor
public class AdminUser {

	/** The id. */
	@Id
	@Column(name = "admin_user_id")
	private Long id;

	/** The sign in name. */
	@Column(name = "username", nullable = false, insertable = false, updatable = false)
	private String username;

	/** The encoded password. */
	@Column(name = "password_hash", nullable = false, insertable = false, updatable = false)
	private String passwordHash;

	/** The role (ADMIN or USER). */
	@Column(name = "role", nullable = false, insertable = false, updatable = false)
	private String role;

	/** Whether the user can sign in. */
	@Column(name = "active", nullable = false, insertable = false, updatable = false)
	private boolean active;

}
