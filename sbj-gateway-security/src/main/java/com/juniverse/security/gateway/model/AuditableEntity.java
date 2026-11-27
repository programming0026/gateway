package com.juniverse.security.gateway.model;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import lombok.Getter;
import lombok.Setter;

/**
 * Base class of the entities: it keeps the creation and modification date and
 * time, always in UTC.
 *
 * @author Java Universe
 */
@MappedSuperclass
@Getter
@Setter
public abstract class AuditableEntity {

	/** The creation date and time (UTC). */
	@Column(name = "creation_datetime", updatable = false)
	private LocalDateTime creationDatetime;

	/** The last modification date and time (UTC). */
	@Column(name = "modification_datetime")
	private LocalDateTime modificationDatetime;

	/**
	 * Sets both dates when the entity is created.
	 */
	@PrePersist
	protected void onCreate() {
		LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
		this.creationDatetime = now;
		this.modificationDatetime = now;
	}

	/**
	 * Refreshes the modification date when the entity is updated.
	 */
	@PreUpdate
	protected void onUpdate() {
		this.modificationDatetime = LocalDateTime.now(ZoneOffset.UTC);
	}

}
