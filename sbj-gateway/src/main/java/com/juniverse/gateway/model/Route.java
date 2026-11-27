package com.juniverse.gateway.model;

import java.time.LocalDateTime;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.format.annotation.DateTimeFormat;

import com.fasterxml.jackson.annotation.JsonIgnore;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Table("route")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Route {
	
	/** The id. */
	@Id
	@Column("route_id")
	private Long id;
	
	/** The path. */
	@Column("path")  
	private String path;
	
	/** The name. */
	@Column("name")
	private String name;
	
	/** The uri. */
	@Column("uri")
	private String uri;
	
	/** Path prefix of the endpoints of the route, e.g. /project-a (empty = none). */
	@Column("prefix")
	private String prefix;

	/**
	 * Path added in front of the path that is forwarded to the target, after the prefix was removed
	 * (e.g. /api: /jsonmock/countries is sent to the target as /api/countries). Empty = none.
	 */
	@Column("target_prefix")
	private String targetPrefix;

	/** Whether the route is loaded (a disabled route answers 404). */
	@Column("enabled")
	private Boolean enabled;

	/** Allowed HTTP methods, comma separated; null or empty = every method. */
	@Column("methods")
	private String methods;

	/** Number of leading path segments removed before forwarding (0 = none). */
	@Column("strip_prefix")
	private Integer stripPrefix;

	/** Maximum time to wait for the response of the target, in milliseconds; null = the default. */
	@Column("response_timeout_ms")
	private Integer responseTimeoutMs;

	/** Retries of a failed GET/HEAD/OPTIONS request (0 = none). */
	@Column("retries")
	private Integer retries;

	/** Whether a circuit breaker protects the target of the route. */
	@Column("circuit_breaker_enabled")
	private Boolean circuitBreakerEnabled;

	@DateTimeFormat(pattern = "dd/MM/yyyy HH:mm:ss")
    @Column("creation_datetime")
    @CreatedDate
    @JsonIgnore
    private LocalDateTime creationDatetime;

    @DateTimeFormat(pattern = "dd/MM/yyyy HH:mm:ss")
    @Column("modification_datetime")
    @LastModifiedDate
    @JsonIgnore
    private LocalDateTime modificationDatetime;
    
}
