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
import lombok.ToString;

/**
 * API key allowed to consume a route. Only the SHA-256 hash of the key is
 * stored. The table is maintained by the admin-gateway project; this project
 * only reads it.
 *
 * @author Java Universe
 */
@Table("api_key")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiKey {

	/** The id. */
	@Id
	@Column("api_key_id")
	private Long id;

	/** The route name the key is valid for (matches {@code route.name}). */
	@Column("route_name")
	private String routeName;

	/** The lowercase hexadecimal SHA-256 hash of the key. */
	@Column("key_hash")
	@ToString.Exclude
	private String keyHash;

	/** The expiration date and time (null means it does not expire). */
	@Column("expiration_datetime")
	private LocalDateTime expirationDatetime;

	/** Whether the key is currently active. */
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
