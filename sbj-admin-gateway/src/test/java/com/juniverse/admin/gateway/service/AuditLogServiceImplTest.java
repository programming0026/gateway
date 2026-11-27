package com.juniverse.admin.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.juniverse.admin.gateway.dto.AuditLogDto;
import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.enums.AuditAction;
import com.juniverse.admin.gateway.model.AuditLog;
import com.juniverse.admin.gateway.repository.AuditLogRepository;

/**
 * Tests for {@link AuditLogServiceImpl}.
 */
public class AuditLogServiceImplTest {

	private final AuditLogRepository repository = mock(AuditLogRepository.class);

	private final AuditLogServiceImpl service = new AuditLogServiceImpl(repository);

	@Test
	public void savesTheEntry() {
		service.record("admin", AuditAction.CREATE, "routes", "5", "10.0.0.1");

		ArgumentCaptor<AuditLog> saved = ArgumentCaptor.forClass(AuditLog.class);
		verify(repository).save(saved.capture());
		assertEquals("admin", saved.getValue().getActor());
		assertEquals(AuditAction.CREATE, saved.getValue().getAction());
		assertEquals("routes", saved.getValue().getResource());
		assertEquals("5", saved.getValue().getResourceId());
		assertEquals("10.0.0.1", saved.getValue().getClientIp());
	}

	@Test
	public void aFailureWritingTheEntryDoesNotReachTheCaller() {
		when(repository.save(any(AuditLog.class))).thenThrow(new IllegalStateException("db down"));

		service.record("admin", AuditAction.DELETE, "routes", "5", null);
	}

	@Test
	public void listsTheNewestFirst() {
		AuditLog entry = new AuditLog();
		entry.setId(9L);
		entry.setActor("admin");
		entry.setAction(AuditAction.UPDATE);
		entry.setResource("routes");
		entry.setOccurredDatetime(LocalDateTime.of(2026, 1, 1, 10, 0));
		ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
		when(repository.findAll(pageable.capture())).thenReturn(new PageImpl<>(List.of(entry)));

		PageDto<AuditLogDto> page = service.findAll(0, 10);

		assertEquals(1, page.content().size());
		assertEquals("admin", page.content().get(0).actor());
		assertEquals("id: DESC", pageable.getValue().getSort().toString());
	}
}
