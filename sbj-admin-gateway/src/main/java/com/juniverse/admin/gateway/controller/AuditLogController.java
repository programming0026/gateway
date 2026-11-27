package com.juniverse.admin.gateway.controller;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.juniverse.admin.gateway.documentation.AdminApiResponses;
import com.juniverse.admin.gateway.dto.AuditLogDto;
import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.service.AuditLogService;
import com.juniverse.admin.gateway.util.Constants;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;

/**
 * Read-only access to the audit log.
 *
 * @author Java Universe
 */
@RestController
@RequestMapping(Constants.AUDIT_LOGS_PATH)
@RequiredArgsConstructor
@AdminApiResponses
@SecurityRequirement(name = Constants.BASIC_AUTH_SCHEME)
@Tag(name = "Audit log",
		description = "Who created, updated or deleted what through this API, and when. The data of the requests "
				+ "is never kept. Entries cannot be changed or deleted through the API")
public class AuditLogController {

	/** The audit log service. */
	private final AuditLogService auditLogService;

	/**
	 * Finds a page of entries.
	 *
	 * @param page the zero based page number
	 * @param size the page size
	 * @return the page
	 */
	@GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "List the audit log", description = "Returns a page of entries, the newest first")
	@ApiResponse(responseCode = "200", description = "The page of entries")
	public PageDto<AuditLogDto> findAll(
			@Parameter(description = "Zero based page number") @RequestParam(defaultValue = Constants.DEFAULT_PAGE) @Min(0) int page,
			@Parameter(description = "Page size (1-100)") @RequestParam(defaultValue = Constants.DEFAULT_PAGE_SIZE) @Min(1) @Max(Constants.MAX_PAGE_SIZE) int size) {
		return auditLogService.findAll(page, size);
	}
}
