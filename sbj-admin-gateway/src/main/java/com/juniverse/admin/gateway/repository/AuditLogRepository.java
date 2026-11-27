package com.juniverse.admin.gateway.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.juniverse.admin.gateway.model.AuditLog;

/**
 * Repository of audit log entries.
 *
 * @author Java Universe
 */
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}
