package com.juniverse.admin.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

import com.juniverse.admin.gateway.dto.IpRangeRuleDto;
import com.juniverse.admin.gateway.dto.IpRangeRuleRequestDto;
import com.juniverse.admin.gateway.dto.RateLimitDto;
import com.juniverse.admin.gateway.dto.RateLimitRequestDto;
import com.juniverse.admin.gateway.dto.RequiredHeaderDto;
import com.juniverse.admin.gateway.dto.RequiredHeaderRequestDto;
import com.juniverse.admin.gateway.enums.IpRuleType;
import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.model.IpRangeRule;
import com.juniverse.admin.gateway.model.RateLimit;
import com.juniverse.admin.gateway.model.RequiredHeader;
import com.juniverse.admin.gateway.repository.CorsRuleRepository;
import com.juniverse.admin.gateway.repository.ApiKeyRepository;
import com.juniverse.admin.gateway.repository.IpRangeRuleRepository;
import com.juniverse.admin.gateway.repository.RateLimitRepository;
import com.juniverse.admin.gateway.repository.RequiredHeaderRepository;
import com.juniverse.admin.gateway.repository.RouteRepository;
import com.juniverse.admin.gateway.repository.RouteSecurityRepository;

/**
 * Unit tests for the IP range rule, rate limit, required header and route
 * reference services.
 */
public class RuleServicesTest {

	private final RouteReferenceService routeReferenceService = mock(RouteReferenceService.class);

	// ---- IP range rules ----

	private final IpRangeRuleRepository ipRepository = mock(IpRangeRuleRepository.class);

	private final IpRangeRuleServiceImpl ipService = new IpRangeRuleServiceImpl(ipRepository, routeReferenceService);

	private IpRangeRule ipRule(Long id) {
		IpRangeRule rule = new IpRangeRule();
		rule.setId(id);
		rule.setRouteName("a");
		rule.setCidr("10.0.0.0/8");
		rule.setRuleType(IpRuleType.ALLOW);
		return rule;
	}

	@Test
	public void globalIpRuleIsStoredWithANullRoute() {
		when(ipRepository.save(any(IpRangeRule.class))).thenAnswer(i -> {
			IpRangeRule rule = i.getArgument(0);
			rule.setId(1L);
			return rule;
		});

		IpRangeRuleDto created = ipService.create(new IpRangeRuleRequestDto("  ", " 203.0.113.9 ", IpRuleType.DENY, null));

		assertNull(created.routeName());
		assertEquals("203.0.113.9", created.cidr());
		assertTrue(created.active());
		verify(routeReferenceService, never()).requireExistingRoute(any());
	}

	@Test
	public void routeIpRuleRequiresAnExistingRoute() {
		when(ipRepository.save(any(IpRangeRule.class))).thenAnswer(i -> i.getArgument(0));

		ipService.create(new IpRangeRuleRequestDto("a", "10.0.0.0/8", IpRuleType.ALLOW, false));

		verify(routeReferenceService).requireExistingRoute("a");
	}

	@Test
	public void ipRuleUpdateKeepsTheActiveFlagWhenOmittedAndDeleteWorks() {
		IpRangeRule rule = ipRule(3L);
		rule.setActive(false);
		when(ipRepository.findById(3L)).thenReturn(Optional.of(rule));
		when(ipRepository.save(any(IpRangeRule.class))).thenAnswer(i -> i.getArgument(0));

		IpRangeRuleDto updated = ipService.update(3L, new IpRangeRuleRequestDto("a", "192.168.0.0/16", IpRuleType.DENY, null));
		ipService.delete(3L);

		assertFalse(updated.active());
		assertEquals(IpRuleType.DENY, updated.ruleType());
		verify(ipRepository).delete(rule);
	}

	@Test
	public void ipRulesCanBeFilteredByRoute() {
		when(ipRepository.findByRouteName(any(), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(ipRule(1L))));
		when(ipRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

		assertEquals(1, ipService.findAll(" a ", 0, 10).content().size());
		assertEquals(0, ipService.findAll(null, 0, 10).content().size());
		verify(ipRepository).findByRouteName(org.mockito.ArgumentMatchers.eq("a"), any(Pageable.class));
	}

	@Test
	public void missingIpRuleIsA404() {
		when(ipRepository.findById(99L)).thenReturn(Optional.empty());

		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServicioException.class, () -> ipService.findById(99L)).getStatus());
	}

	// ---- Rate limits ----

	private final RateLimitRepository rateRepository = mock(RateLimitRepository.class);

	private final RateLimitServiceImpl rateService = new RateLimitServiceImpl(rateRepository, routeReferenceService);

	@Test
	public void createsTheRateLimitOfARoute() {
		when(rateRepository.save(any(RateLimit.class))).thenAnswer(i -> {
			RateLimit limit = i.getArgument(0);
			limit.setId(2L);
			return limit;
		});

		RateLimitDto created = rateService.create(new RateLimitRequestDto(" a ", 5, 10, null, null, null, null, null));

		assertEquals("a", created.routeName());
		assertEquals(5, created.replenishRate());
		assertEquals(10, created.burstCapacity());
		assertTrue(created.active());
		verify(routeReferenceService).requireExistingRoute("a");
	}

	@Test
	public void storesTheIdentityLimitOfARoute() {
		when(rateRepository.save(any(RateLimit.class))).thenAnswer(i -> i.getArgument(0));

		RateLimitDto created = rateService.create(new RateLimitRequestDto("a", 5, 10, 50, 100, null, null, null));

		assertEquals(50, created.identityReplenishRate());
		assertEquals(100, created.identityBurstCapacity());
	}

	@Test
	public void theIdentityLimitIsOptional() {
		when(rateRepository.save(any(RateLimit.class))).thenAnswer(i -> i.getArgument(0));

		RateLimitDto created = rateService.create(new RateLimitRequestDto("a", 5, 10, null, null, null, null, null));

		org.junit.jupiter.api.Assertions.assertNull(created.identityReplenishRate());
		org.junit.jupiter.api.Assertions.assertNull(created.identityBurstCapacity());
	}

	@Test
	public void aRouteCanOnlyHaveOneRateLimit() {
		when(rateRepository.existsByRouteName("a")).thenReturn(true);

		ServicioException ex = assertThrows(ServicioException.class,
				() -> rateService.create(new RateLimitRequestDto("a", 5, 10, null, null, null, null, null)));

		assertEquals(HttpStatus.CONFLICT, ex.getStatus());
		verify(rateRepository, never()).save(any());
	}

	@Test
	public void updatingTheLimitOfTheSameRouteDoesNotCheckUniqueness() {
		RateLimit limit = new RateLimit();
		limit.setId(2L);
		limit.setRouteName("a");
		when(rateRepository.findById(2L)).thenReturn(Optional.of(limit));
		when(rateRepository.save(any(RateLimit.class))).thenAnswer(i -> i.getArgument(0));

		RateLimitDto updated = rateService.update(2L, new RateLimitRequestDto("a", 1, 2, null, null, null, null, false));

		assertEquals(1, updated.replenishRate());
		assertFalse(updated.active());
		verify(rateRepository, never()).existsByRouteNameAndIdNot(any(), any());
	}

	@Test
	public void movingARateLimitToARouteThatHasOneIsAConflict() {
		RateLimit limit = new RateLimit();
		limit.setId(2L);
		limit.setRouteName("a");
		when(rateRepository.findById(2L)).thenReturn(Optional.of(limit));
		when(rateRepository.existsByRouteNameAndIdNot("b", 2L)).thenReturn(true);

		ServicioException ex = assertThrows(ServicioException.class,
				() -> rateService.update(2L, new RateLimitRequestDto("b", 1, 2, null, null, null, null, null)));

		assertEquals(HttpStatus.CONFLICT, ex.getStatus());
	}

	@Test
	public void missingRateLimitIsA404() {
		when(rateRepository.findById(99L)).thenReturn(Optional.empty());

		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServicioException.class, () -> rateService.delete(99L)).getStatus());
	}

	// ---- Required headers ----

	private final RequiredHeaderRepository headerRepository = mock(RequiredHeaderRepository.class);

	private final RequiredHeaderServiceImpl headerService = new RequiredHeaderServiceImpl(headerRepository,
			routeReferenceService);

	@Test
	public void createsAGlobalRequiredHeaderNormalizingBlanks() {
		when(headerRepository.save(any(RequiredHeader.class))).thenAnswer(i -> {
			RequiredHeader header = i.getArgument(0);
			header.setId(4L);
			return header;
		});

		RequiredHeaderDto created = headerService.create(new RequiredHeaderRequestDto("", " X-Tenant-Id ", "  ", null));

		assertNull(created.routeName());
		assertEquals("X-Tenant-Id", created.headerName());
		assertNull(created.valuePattern());
		assertTrue(created.active());
		verify(routeReferenceService, never()).requireExistingRoute(any());
	}

	@Test
	public void updatesAndDeletesARequiredHeader() {
		RequiredHeader header = new RequiredHeader();
		header.setId(4L);
		header.setHeaderName("X-Old");
		when(headerRepository.findById(4L)).thenReturn(Optional.of(header));
		when(headerRepository.save(any(RequiredHeader.class))).thenAnswer(i -> i.getArgument(0));

		RequiredHeaderDto updated = headerService.update(4L,
				new RequiredHeaderRequestDto("a", "X-New", "[a-z]{3}", false));
		headerService.delete(4L);

		assertEquals("X-New", updated.headerName());
		assertEquals("[a-z]{3}", updated.valuePattern());
		assertFalse(updated.active());
		verify(routeReferenceService).requireExistingRoute("a");
		verify(headerRepository).delete(header);
	}

	@Test
	public void missingRequiredHeaderIsA404() {
		when(headerRepository.findById(99L)).thenReturn(Optional.empty());

		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServicioException.class, () -> headerService.findById(99L)).getStatus());
	}

	// ---- Route references ----

	@Test
	public void routeReferencesLookAtEveryRuleTable() {
		RouteRepository routes = mock(RouteRepository.class);
		IpRangeRuleRepository ips = mock(IpRangeRuleRepository.class);
		RateLimitRepository rates = mock(RateLimitRepository.class);
		RouteSecurityRepository securities = mock(RouteSecurityRepository.class);
		ApiKeyRepository keys = mock(ApiKeyRepository.class);
		RequiredHeaderRepository headers = mock(RequiredHeaderRepository.class);
		RouteReferenceServiceImpl service = new RouteReferenceServiceImpl(routes, ips, rates, securities, keys, headers, mock(CorsRuleRepository.class));

		assertFalse(service.isReferenced("a"));
		when(keys.existsByRouteName("a")).thenReturn(true);
		assertTrue(service.isReferenced("a"));

		when(routes.existsByName("a")).thenReturn(true);
		service.requireExistingRoute("a");
		ServicioException ex = assertThrows(ServicioException.class, () -> service.requireExistingRoute("zzz"));
		assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
	}


	@Test
	public void storesTheQuotasOfARoute() {
		when(rateRepository.save(any(RateLimit.class))).thenAnswer(i -> i.getArgument(0));

		RateLimitDto created = rateService.create(new RateLimitRequestDto("a", 5, 10, null, null, 1000L, 30000L, null));

		assertEquals(1000L, created.dailyQuota());
		assertEquals(30000L, created.monthlyQuota());
	}

	@Test
	public void theQuotasAreOptional() {
		when(rateRepository.save(any(RateLimit.class))).thenAnswer(i -> i.getArgument(0));

		RateLimitDto created = rateService.create(new RateLimitRequestDto("a", 5, 10, null, null, null, null, null));

		org.junit.jupiter.api.Assertions.assertNull(created.dailyQuota());
		org.junit.jupiter.api.Assertions.assertNull(created.monthlyQuota());
	}
}
