package com.juniverse.admin.gateway.model;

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
 * Header that requests must carry, globally or for one route.
 *
 * @author Java Universe
 */
@Entity
@Table(name = "required_header")
@Getter
@Setter
@NoArgsConstructor
public class RequiredHeader extends AuditableEntity {

	/** The id. */
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "required_header_id")
	private Long id;

	/** The route name (null: every route). */
	@Column(name = "route_name")
	private String routeName;

	/** The header name. */
	@Column(name = "header_name", nullable = false)
	private String headerName;

	/** Optional regular expression the whole value must match. */
	@Column(name = "value_pattern")
	private String valuePattern;

	/** Whether the rule is active. */
	@Column(name = "active", nullable = false)
	private boolean active = true;

}
