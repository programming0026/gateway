package com.juniverse.admin.gateway.enums;

/**
 * Kind of change recorded in the audit log.
 *
 * @author Java Universe
 */
public enum AuditAction {

	/** Something was created. */
	CREATE,
	/** Something was updated. */
	UPDATE,
	/** Something was deleted. */
	DELETE
}
