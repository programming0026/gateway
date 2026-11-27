package com.juniverse.gateway.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests for {@link CorrelationIdUtils}.
 */
class CorrelationIdUtilsTest {

	@Test
	void keepsASafeId() {
		assertEquals("req-1.A_b", CorrelationIdUtils.resolve("req-1.A_b"));
	}

	@Test
	void replacesMissingOrUnsafeIds() {
		assertTrue(CorrelationIdUtils.resolve(null).matches("[0-9a-f-]{36}"));
		assertTrue(CorrelationIdUtils.resolve("").matches("[0-9a-f-]{36}"));
		assertNotEquals("a b", CorrelationIdUtils.resolve("a b"));
		assertNotEquals("a\nb", CorrelationIdUtils.resolve("a\nb"));
		assertFalse(CorrelationIdUtils.isValid("x".repeat(65)));
		assertTrue(CorrelationIdUtils.isValid("x".repeat(64)));
	}

	@Test
	void generatesDifferentIds() {
		assertNotEquals(CorrelationIdUtils.resolve(null), CorrelationIdUtils.resolve(null));
	}
}
