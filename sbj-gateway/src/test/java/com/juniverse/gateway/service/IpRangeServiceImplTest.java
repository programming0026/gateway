package com.juniverse.gateway.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.juniverse.gateway.enums.IpRuleType;
import com.juniverse.gateway.model.IpRangeRule;
import com.juniverse.gateway.repository.IpRangeRuleRepository;

import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

/**
 * Unit tests for {@link IpRangeServiceImpl}.
 */
public class IpRangeServiceImplTest {

	private final IpRangeRuleRepository repository = mock(IpRangeRuleRepository.class);

	private IpRangeServiceImpl service(IpRangeRule... rules) {
		when(repository.findAllByActiveTrue()).thenReturn(Flux.just(rules));
		return new IpRangeServiceImpl(repository, 60);
	}

	private static IpRangeRule rule(String route, String cidr, IpRuleType type) {
		return IpRangeRule.builder().routeName(route).cidr(cidr).ruleType(type).build();
	}

	private void expect(IpRangeServiceImpl service, String route, String ip, boolean allowed) {
		StepVerifier.create(service.isAllowed(route, ip)).expectNext(allowed).verifyComplete();
	}

	@Test
	public void allowsEverythingWhenThereAreNoRules() {
		expect(service(), "a", "8.8.8.8", true);
	}

	@Test
	public void globalDenyRangeBlocksEveryRoute() {
		IpRangeServiceImpl service = service(rule(null, "203.0.113.0/24", IpRuleType.DENY));

		expect(service, "a", "203.0.113.50", false);
		expect(service, "b", "203.0.113.50", false);
		expect(service, "a", "198.51.100.1", true);
	}

	@Test
	public void routeDenyRangeOnlyBlocksThatRoute() {
		IpRangeServiceImpl service = service(rule("a", "203.0.113.0/24", IpRuleType.DENY));

		expect(service, "a", "203.0.113.50", false);
		expect(service, "b", "203.0.113.50", true);
	}

	@Test
	public void routeAllowRangesRestrictOnlyThatRoute() {
		IpRangeServiceImpl service = service(rule("a", "10.0.0.0/8", IpRuleType.ALLOW));

		expect(service, "a", "10.5.5.5", true);
		expect(service, "a", "8.8.8.8", false);
		expect(service, "b", "8.8.8.8", true);
	}

	@Test
	public void globalAllowRangesApplyToRoutesWithoutTheirOwn() {
		IpRangeServiceImpl service = service(rule("", "10.0.0.0/8", IpRuleType.ALLOW),
				rule("vpn", "172.16.0.0/12", IpRuleType.ALLOW));

		expect(service, "a", "10.1.1.1", true);
		expect(service, "a", "172.16.0.1", false);
		expect(service, "vpn", "172.16.0.1", true);
		expect(service, "vpn", "10.1.1.1", false);
	}

	@Test
	public void denyWinsOverAllow() {
		IpRangeServiceImpl service = service(rule("a", "10.0.0.0/8", IpRuleType.ALLOW),
				rule("a", "10.9.0.0/16", IpRuleType.DENY));

		expect(service, "a", "10.1.1.1", true);
		expect(service, "a", "10.9.1.1", false);
	}

	@Test
	public void withoutRouteOnlyGlobalRulesApply() {
		IpRangeServiceImpl service = service(rule("a", "10.0.0.0/8", IpRuleType.ALLOW),
				rule(null, "203.0.113.0/24", IpRuleType.DENY));

		expect(service, null, "8.8.8.8", true);
		expect(service, null, "203.0.113.1", false);
	}

	@Test
	public void rejectsMissingOrInvalidIpWhenRulesApply() {
		IpRangeServiceImpl service = service(rule("a", "10.0.0.0/8", IpRuleType.ALLOW));

		expect(service, "a", null, false);
		expect(service, "a", "not-an-ip", false);
		expect(service, "a", "localhost", false);
		expect(service, "b", null, true);
	}

	@Test
	public void supportsIpv6Ranges() {
		IpRangeServiceImpl service = service(rule("a", "2001:db8::/32", IpRuleType.ALLOW));

		expect(service, "a", "2001:db8::1", true);
		expect(service, "a", "2001:db9::1", false);
	}

	@Test
	public void ignoresInvalidRules() {
		IpRangeServiceImpl service = service(rule("a", "garbage", IpRuleType.DENY),
				rule("a", "10.0.0.0/8", null));

		expect(service, "a", "10.1.1.1", true);
	}

	@Test
	public void propagatesDatabaseErrors() {
		when(repository.findAllByActiveTrue()).thenReturn(Flux.error(new IllegalStateException("db down")));
		IpRangeServiceImpl service = new IpRangeServiceImpl(repository, 60);

		StepVerifier.create(service.isAllowed("a", "10.0.0.1")).expectError(IllegalStateException.class).verify();
	}

}
