package com.juniverse.admin.gateway.service;

import com.juniverse.admin.gateway.dto.AuditLogDto;
import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.enums.AuditAction;

/**
 * Records and lists the changes made through the administration API.
 *
 * @author Java Universe
 */
public interface AuditLogService {

	/**
	 * Records a change. It never fails: a problem writing the entry is logged and the change that
	 * was already made is not affected.
	 *
	 * @param actor      the user
	 * @param action     the kind of change
	 * @param resource   the resource
	 * @param resourceId the id of the item, may be null
	 * @param clientIp   the address of the request, may be null
	 */
	void record(String actor, AuditAction action, String resource, String resourceId, String clientIp);

	/**
	 * Finds a page of entries, the newest first.
	 *
	 * @param page the zero based page number
	 * @param size the page size
	 * @return the page
	 */
	PageDto<AuditLogDto> findAll(int page, int size);
}
