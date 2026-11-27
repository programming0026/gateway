package com.juniverse.admin.gateway.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;

import org.junit.jupiter.api.Test;

import com.juniverse.admin.gateway.enums.JwtAlgorithm;

/**
 * Unit tests for the utility classes.
 */
public class UtilsTest {

	private static String pem(int bits) throws Exception {
		KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
		generator.initialize(bits);
		KeyPair pair = generator.generateKeyPair();
		return "-----BEGIN PUBLIC KEY-----\n"
				+ Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(pair.getPublic().getEncoded())
				+ "\n-----END PUBLIC KEY-----";
	}

	@Test
	public void acceptsIpsAndCidrRanges() {
		assertTrue(CidrUtils.isValidCidr("10.0.0.0/8"));
		assertTrue(CidrUtils.isValidCidr("203.0.113.5"));
		assertTrue(CidrUtils.isValidCidr("0.0.0.0/0"));
		assertTrue(CidrUtils.isValidCidr("2001:db8::/32"));
		assertTrue(CidrUtils.isValidCidr("::1"));
		assertTrue(CidrUtils.isValidCidr(" 10.0.0.0/8 "));
	}

	@Test
	public void rejectsInvalidCidrsAndHostNames() {
		assertFalse(CidrUtils.isValidCidr("10.0.0.0/33"));
		assertFalse(CidrUtils.isValidCidr("10.0.0.0/-1"));
		assertFalse(CidrUtils.isValidCidr("10.0.0.0/x"));
		assertFalse(CidrUtils.isValidCidr("10.0.0.0/8/8"));
		assertFalse(CidrUtils.isValidCidr("300.1.1.1"));
		assertFalse(CidrUtils.isValidCidr("localhost"));
		assertFalse(CidrUtils.isValidCidr("example.com"));
		assertFalse(CidrUtils.isValidCidr("2001:db8::/129"));
		assertFalse(CidrUtils.isValidCidr(""));
		assertFalse(CidrUtils.isValidCidr(null));
	}

	@Test
	public void sha256MatchesTheGatewayHash() {
		// The gateway hashes the keys it receives the same way: a hash stored here must be accepted there
		assertEquals("2809c93358750a2d9574fc2a2c1f3942c2d7c5b0e70ac2f8dc7e1422272f6fd6",
				HashUtils.sha256Hex("test-api-key-0001"));
	}

	@Test
	public void generatedApiKeysAreRandomAndWellFormed() {
		String first = ApiKeyGenerator.generate();
		String second = ApiKeyGenerator.generate();

		assertTrue(first.startsWith(Constants.API_KEY_PREFIX));
		assertEquals(Constants.API_KEY_PREFIX.length() + 43, first.length());
		assertTrue(first.matches("^sbj_[A-Za-z0-9_-]+$"));
		assertNotEquals(first, second);
	}

	@Test
	public void validatesHs256Secrets() {
		assertTrue(JwtKeyUtils.isValid(JwtAlgorithm.HS256, "0123456789-0123456789-0123456789-ab"));
		assertFalse(JwtKeyUtils.isValid(JwtAlgorithm.HS256, "too-short"));
		assertFalse(JwtKeyUtils.isValid(JwtAlgorithm.HS256, "  "));
		assertFalse(JwtKeyUtils.isValid(JwtAlgorithm.HS256, null));
		assertFalse(JwtKeyUtils.isValid(null, "0123456789-0123456789-0123456789-ab"));
	}

	@Test
	public void validatesRs256PublicKeys() throws Exception {
		assertTrue(JwtKeyUtils.isValid(JwtAlgorithm.RS256, pem(2048)));
		assertFalse(JwtKeyUtils.isValid(JwtAlgorithm.RS256, pem(1024)));
		assertFalse(JwtKeyUtils.isValid(JwtAlgorithm.RS256, "not a key"));
		assertFalse(JwtKeyUtils.isValid(JwtAlgorithm.RS256, "-----BEGIN PUBLIC KEY-----\nAAAA\n-----END PUBLIC KEY-----"));
	}

	@Test
	public void convertsTimesInUtc() {
		Instant instant = Instant.parse("2027-01-01T10:15:30Z");

		LocalDateTime local = TimeUtils.toLocalDateTime(instant);

		assertEquals(LocalDateTime.of(2027, 1, 1, 10, 15, 30), local);
		assertEquals(instant, TimeUtils.toInstant(local));
		assertNull(TimeUtils.toInstant(null));
		assertNull(TimeUtils.toLocalDateTime(null));
	}

	@Test
	public void turnsBlankTextIntoNull() {
		assertNull(TextUtils.blankToNull(null));
		assertNull(TextUtils.blankToNull("   "));
		assertEquals("a", TextUtils.blankToNull("  a "));
	}

}
