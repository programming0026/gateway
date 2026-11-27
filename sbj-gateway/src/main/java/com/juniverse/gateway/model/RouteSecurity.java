package com.juniverse.gateway.model;

import java.time.LocalDateTime;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import com.juniverse.gateway.enums.AuthMode;
import com.juniverse.gateway.enums.JwtAlgorithm;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * Authentication required by a route (one route per project) and the key used
 * to verify its JWTs. The table is maintained by the admin-gateway project;
 * this project only reads it.
 *
 * @author Java Universe
 */
@Table("route_security")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RouteSecurity {

	/** The id. */
	@Id
	@Column("route_security_id")
	private Long id;

	/** The route name this configuration applies to (matches {@code route.name}). */
	@Column("route_name")
	private String routeName;

	/** The authentication mode. */
	@Column("auth_mode")
	private AuthMode authMode;

	/** The JWT signature algorithm (only for JWT modes). */
	@Column("jwt_algorithm")
	private JwtAlgorithm jwtAlgorithm;

	/** The HS256 shared secret or the RS256 PEM public key (only for JWT modes). */
	@Column("jwt_key")
	@ToString.Exclude
	private String jwtKey;

	/** Whether the configuration is currently active. */
	@Column("active")
	private Boolean active;

	/** The creation date and time. */
	@Column("creation_datetime")
	@CreatedDate
	private LocalDateTime creationDatetime;

	/** The last modification date and time. */
	@Column("modification_datetime")
	@LastModifiedDate
	private LocalDateTime modificationDatetime;

}
