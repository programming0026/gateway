package com.juniverse.gateway.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetAddress;

import org.junit.jupiter.api.Test;

import com.juniverse.gateway.dto.CidrDto;

/**
 * Unit tests for {@link CidrUtils}.
 */
public class CidrUtilsTest {

	private static InetAddress ip(String text) {
		return CidrUtils.parseIp(text).orElseThrow();
	}

	private static CidrDto cidr(String text) {
		return CidrUtils.parseCidr(text).orElseThrow();
	}

	@Test
	public void ipv4RangeContainsItsAddresses() {
		CidrDto range = cidr("10.1.0.0/16");

		assertTrue(CidrUtils.contains(range, ip("10.1.0.1")));
		assertTrue(CidrUtils.contains(range, ip("10.1.255.255")));
		assertFalse(CidrUtils.contains(range, ip("10.2.0.1")));
		assertFalse(CidrUtils.contains(range, ip("11.1.0.1")));
	}

	@Test
	public void rangeWithHostBitsIsNormalized() {
		CidrDto range = cidr("192.168.1.77/24");

		assertEquals("192.168.1.0", range.network().getHostAddress());
		assertTrue(CidrUtils.contains(range, ip("192.168.1.200")));
	}

	@Test
	public void prefixThatIsNotAMultipleOfEight() {
		CidrDto range = cidr("172.16.0.0/12");

		assertTrue(CidrUtils.contains(range, ip("172.31.255.255")));
		assertFalse(CidrUtils.contains(range, ip("172.32.0.1")));
	}

	@Test
	public void plainIpIsASingleAddressRange() {
		CidrDto range = cidr("203.0.113.5");

		assertEquals(32, range.prefixLength());
		assertTrue(CidrUtils.contains(range, ip("203.0.113.5")));
		assertFalse(CidrUtils.contains(range, ip("203.0.113.6")));
	}

	@Test
	public void prefixZeroMatchesEverythingOfTheSameFamily() {
		CidrDto range = cidr("0.0.0.0/0");

		assertTrue(CidrUtils.contains(range, ip("8.8.8.8")));
		assertFalse(CidrUtils.contains(range, ip("2001:db8::1")));
	}

	@Test
	public void ipv6Range() {
		CidrDto range = cidr("2001:db8::/32");

		assertTrue(CidrUtils.contains(range, ip("2001:db8:abcd::1")));
		assertFalse(CidrUtils.contains(range, ip("2001:db9::1")));
		assertFalse(CidrUtils.contains(range, ip("10.0.0.1")));
	}

	@Test
	public void ipv6ScopeIdIsIgnored() {
		assertTrue(CidrUtils.parseIp("fe80::1%eth0").isPresent());
	}

	@Test
	public void rejectsInvalidCidrs() {
		assertTrue(CidrUtils.parseCidr("10.0.0.0/33").isEmpty());
		assertTrue(CidrUtils.parseCidr("10.0.0.0/-1").isEmpty());
		assertTrue(CidrUtils.parseCidr("10.0.0.0/abc").isEmpty());
		assertTrue(CidrUtils.parseCidr("10.0.0.0/8/8").isEmpty());
		assertTrue(CidrUtils.parseCidr("300.0.0.1/8").isEmpty());
		assertTrue(CidrUtils.parseCidr("").isEmpty());
		assertTrue(CidrUtils.parseCidr(null).isEmpty());
	}

	@Test
	public void neverResolvesHostNames() {
		assertTrue(CidrUtils.parseIp("localhost").isEmpty());
		assertTrue(CidrUtils.parseIp("example.com").isEmpty());
		assertTrue(CidrUtils.parseIp("dead.beef").isEmpty());
		assertTrue(CidrUtils.parseIp("1.2.3").isEmpty());
		assertTrue(CidrUtils.parseIp("01.2.3.4").isEmpty());
	}

}
