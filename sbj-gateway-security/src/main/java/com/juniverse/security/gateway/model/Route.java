package com.juniverse.security.gateway.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * A route of the gateway. It is only read, to check that the names used by the clients exist; the
 * routes are managed by sbj-admin-gateway.
 *
 * @author Java Universe
 */
@Entity
@Table(name = "route")
@Getter
@NoArgsConstructor
public class Route {

	/** The id. */
	@Id
	@Column(name = "route_id")
	private Long id;

	/** The route name. */
	@Column(name = "name", nullable = false, insertable = false, updatable = false)
	private String name;

}
