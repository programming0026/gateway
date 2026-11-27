package com.juniverse.gateway.model;

import java.time.LocalDateTime;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * CORS policy of a route, or of every route when the route name is null. The table is maintained
 * by the admin-gateway project; this project only reads it.
 *
 * @author Java Universe
 */
@Table("cors_rule")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorsRule {

	/** The id. */
	@Id
	@Column("cors_rule_id")
	private Long id;

	/** The route name; null or blank = every route. */
	@Column("route_name")
	private String routeName;

	/** Allowed origins, comma separated ({@code *} = any). */
	@Column("allowed_origins")
	private String allowedOrigins;

	/** Allowed methods, comma separated. */
	@Column("allowed_methods")
	private String allowedMethods;

	/** Allowed request headers, comma separated ({@code *} = any). */
	@Column("allowed_headers")
	private String allowedHeaders;

	/** Exposed response headers, comma separated. */
	@Column("exposed_headers")
	private String exposedHeaders;

	/** Whether credentials are allowed. */
	@Column("allow_credentials")
	private Boolean allowCredentials;

	/** Seconds a preflight answer may be cached. */
	@Column("max_age_seconds")
	private Integer maxAgeSeconds;

	/** Whether the rule is active. */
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
