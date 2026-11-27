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
 * Header that requests must carry, globally or for one route. The table is
 * maintained by the admin-gateway project; this project only reads it.
 *
 * @author Java Universe
 */
@Table("required_header")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequiredHeader {

	/** The id. */
	@Id
	@Column("required_header_id")
	private Long id;

	/** The route name the rule applies to (null or blank means every route). */
	@Column("route_name")
	private String routeName;

	/** The header name (case insensitive). */
	@Column("header_name")
	private String headerName;

	/** Optional regular expression the whole header value must match. */
	@Column("value_pattern")
	private String valuePattern;

	/** Whether the rule is currently active. */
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
