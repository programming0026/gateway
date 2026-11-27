package com.juniverse.admin.gateway.model;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

import com.juniverse.admin.gateway.enums.AuditAction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Who changed what and when. Only the kind of change and the affected resource are kept, never the
 * data of the request (it may contain secrets). Entries are never updated.
 *
 * @author Java Universe
 */
@Entity
@Table(name = "audit_log")
@Getter
@Setter
@NoArgsConstructor
public class AuditLog {

	/** The id. */
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "audit_log_id")
	private Long id;

	/** The user that made the change. */
	@Column(name = "actor", nullable = false, updatable = false)
	private String actor;

	/** The kind of change. */
	@Enumerated(EnumType.STRING)
	@Column(name = "action", nullable = false, updatable = false)
	private AuditAction action;

	/** The resource that changed (routes, rate-limits, api-keys...). */
	@Column(name = "resource", nullable = false, updatable = false)
	private String resource;

	/** The id of the changed item, when known. */
	@Column(name = "resource_id", updatable = false)
	private String resourceId;

	/** The address the request came from. */
	@Column(name = "client_ip", updatable = false)
	private String clientIp;

	/** When it happened (UTC). */
	@Column(name = "occurred_datetime", nullable = false, updatable = false)
	private LocalDateTime occurredDatetime;

	/**
	 * Sets the date when the entry is created.
	 */
	@PrePersist
	protected void onCreate() {
		if (occurredDatetime == null) {
			occurredDatetime = LocalDateTime.now(ZoneOffset.UTC);
		}
	}
}
