package com.juniverse.gateway.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Date;

import org.junit.jupiter.api.Test;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

/**
 * Tests for {@link IdentityUtils}.
 */
class IdentityUtilsTest {

	private static String token(String subject) throws Exception {
		JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder().expirationTime(new Date(System.currentTimeMillis() + 60000));
		if (subject != null) {
			claims.subject(subject);
		}
		SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims.build());
		jwt.sign(new MACSigner("0123456789abcdef0123456789abcdef"));
		return jwt.serialize();
	}

	@Test
	void apiKeyIdentityIsStableDistinctAndDoesNotContainTheKey() {
		String identity = IdentityUtils.ofApiKey("sbj_secret-key");

		assertEquals(identity, IdentityUtils.ofApiKey("sbj_secret-key"));
		assertNotEquals(identity, IdentityUtils.ofApiKey("sbj_other-key"));
		assertFalse(identity.contains("secret"));
		assertEquals("key:".length() + 32, identity.length());
	}

	@Test
	void jwtIdentityIsItsSubject() throws Exception {
		assertEquals("jwt:billing", IdentityUtils.ofJwt(token("billing")));
	}

	@Test
	void jwtWithoutSubjectOrNotParsableHasNoIdentity() throws Exception {
		assertNull(IdentityUtils.ofJwt(token(null)));
		assertNull(IdentityUtils.ofJwt("not-a-jwt"));
	}
}
