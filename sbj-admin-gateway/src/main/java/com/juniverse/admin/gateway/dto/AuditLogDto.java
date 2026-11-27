package com.juniverse.admin.gateway.dto;

import java.time.Instant;

import com.juniverse.admin.gateway.enums.AuditAction;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * An entry of the audit log.
 *
 * @param id               the id
 * @param actor            the user that made the change
 * @param action           the kind of change
 * @param resource         the resource that changed
 * @param resourceId       the id of the changed item, or null
 * @param clientIp         the address the request came from
 * @param occurredDatetime when it happened (UTC)
 * @author Java Universe
 */
@Schema(description = "Who changed what and when. The data of the request is never kept")
public record AuditLogDto(
		@Schema(description = "Entry id", example = "1") Long id,
		@Schema(description = "User that made the change", example = "admin") String actor,
		@Schema(description = "Kind of change", example = "UPDATE") AuditAction action,
		@Schema(description = "Resource that changed", example = "rate-limits") String resource,
		@Schema(description = "Id of the changed item, when known", example = "3") String resourceId,
		@Schema(description = "Address the request came from", example = "172.18.0.1") String clientIp,
		@Schema(description = "When it happened (UTC)") Instant occurredDatetime) {
}
