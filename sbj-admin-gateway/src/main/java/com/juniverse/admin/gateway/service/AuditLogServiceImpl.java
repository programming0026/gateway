package com.juniverse.admin.gateway.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.juniverse.admin.gateway.dto.AuditLogDto;
import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.enums.AuditAction;
import com.juniverse.admin.gateway.model.AuditLog;
import com.juniverse.admin.gateway.repository.AuditLogRepository;
import com.juniverse.admin.gateway.util.PageUtils;
import com.juniverse.admin.gateway.util.TimeUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Default {@link AuditLogService}.
 *
 * @author Java Universe
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuditLogServiceImpl implements AuditLogService {

	/** The audit log repository. */
	private final AuditLogRepository auditLogRepository;

	/**
	 * Records a change.
	 *
	 * @param actor      the user
	 * @param action     the kind of change
	 * @param resource   the resource
	 * @param resourceId the id of the item, may be null
	 * @param clientIp   the address of the request, may be null
	 */
	@Override
	public void record(String actor, AuditAction action, String resource, String resourceId, String clientIp) {
		try {
			AuditLog entry = new AuditLog();
			entry.setActor(actor);
			entry.setAction(action);
			entry.setResource(resource);
			entry.setResourceId(resourceId);
			entry.setClientIp(clientIp);
			auditLogRepository.save(entry);
		} catch (RuntimeException error) {
			log.error("Unable to record the audit entry: {} {} {} by {}", action, resource, resourceId, actor, error);
		}
	}

	/**
	 * Finds a page of entries.
	 *
	 * @param page the zero based page number
	 * @param size the page size
	 * @return the page
	 */
	@Override
	@Transactional(readOnly = true)
	public PageDto<AuditLogDto> findAll(int page, int size) {
		PageRequest request = PageRequest.of(PageUtils.pageable(page, size).getPageNumber(),
				PageUtils.pageable(page, size).getPageSize(), Sort.by(Sort.Direction.DESC, "id"));
		return PageUtils.toDto(auditLogRepository.findAll(request), this::toDto);
	}

	private AuditLogDto toDto(AuditLog entry) {
		return new AuditLogDto(entry.getId(), entry.getActor(), entry.getAction(), entry.getResource(),
				entry.getResourceId(), entry.getClientIp(), TimeUtils.toInstant(entry.getOccurredDatetime()));
	}
}
