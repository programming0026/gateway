package com.juniverse.admin.gateway.model;

import com.juniverse.admin.gateway.enums.UserRole;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A user of the web console. The table is shared with sbj-gateway-security, which reads it to
 * authenticate the same users.
 *
 * @author Java Universe
 */
@Entity
@Table(name = "admin_user")
@Getter
@Setter
@NoArgsConstructor
public class AdminUser extends AuditableEntity {

	/** The id. */
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "admin_user_id")
	private Long id;

	/** The sign in name. */
	@Column(name = "username", nullable = false)
	private String username;

	/** The password, encoded with the password encoder; never returned by the API. */
	@Column(name = "password_hash", nullable = false)
	private String passwordHash;

	/** The role. */
	@Enumerated(EnumType.STRING)
	@Column(name = "role", nullable = false)
	private UserRole role;

	/** Whether the user can sign in. */
	@Column(name = "active", nullable = false)
	private boolean active = true;

}
