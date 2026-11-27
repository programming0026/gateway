package com.juniverse.gateway.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.juniverse.gateway.dto.RouteSecurityConfigDto;
import com.juniverse.gateway.enums.AuthMode;
import com.juniverse.gateway.enums.JwtAlgorithm;
import com.juniverse.gateway.exception.ServicioException;
import com.juniverse.gateway.util.Constants;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

/**
 * Unit tests for {@link NimbusJwtValidatorImpl}.
 */
public class NimbusJwtValidatorImplTest {

	private static final String SECRET = "0123456789-0123456789-0123456789-ab";

	private static final Instant NOW = Instant.parse("2026-01-01T12:00:00Z");

	private static final String ROUTE = "project-a";

	private static KeyPair rsaKeys;

	private final NimbusJwtValidatorImpl validator = new NimbusJwtValidatorImpl(
			Clock.fixed(NOW, ZoneOffset.UTC), 30);

	private final RouteSecurityConfigDto hsConfig = new RouteSecurityConfigDto(AuthMode.JWT, JwtAlgorithm.HS256,
			SECRET);

	@BeforeAll
	public static void generateKeys() throws Exception {
		KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
		generator.initialize(2048);
		rsaKeys = generator.generateKeyPair();
	}

	private String token(JWSAlgorithm algorithm, JWSSigner signer, Date expiration, Date notBefore)
			throws JOSEException {
		JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder().subject("user");
		if (expiration != null) {
			claims.expirationTime(expiration);
		}
		if (notBefore != null) {
			claims.notBeforeTime(notBefore);
		}
		SignedJWT jwt = new SignedJWT(new JWSHeader(algorithm), claims.build());
		jwt.sign(signer);
		return jwt.serialize();
	}

	private String hsToken(Date expiration) throws JOSEException {
		return token(JWSAlgorithm.HS256, new MACSigner(SECRET.getBytes()), expiration, null);
	}

	private Date in(long seconds) {
		return Date.from(NOW.plusSeconds(seconds));
	}

	private void assertUnauthorized(String message, Runnable action) {
		ServicioException ex = assertThrows(ServicioException.class, action::run);
		assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
		assertEquals(message, ex.getMessage());
	}

	/** Signed HS256 token that is not expired and carries an extra claim. */
	private String hsTokenWithClaim(String name, Object value) throws JOSEException {
		JWTClaimsSet claims = new JWTClaimsSet.Builder().subject("client").expirationTime(in(300)).claim(name, value)
				.build();
		SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
		jwt.sign(new MACSigner(SECRET.getBytes()));
		return jwt.serialize();
	}

	@Test
	public void acceptsATokenWhoseRoutesClaimIncludesTheRoute() throws Exception {
		String token = hsTokenWithClaim("routes", java.util.List.of("other", ROUTE));

		assertDoesNotThrow(() -> validator.validate(token, hsConfig, ROUTE));
	}

	@Test
	public void rejectsATokenIssuedForOtherRoutes() throws Exception {
		String token = hsTokenWithClaim("routes", java.util.List.of("other", "another"));

		assertUnauthorized(Constants.JWT_ROUTE_NOT_ALLOWED_MESSAGE, () -> validator.validate(token, hsConfig, ROUTE));
	}

	@Test
	public void rejectsATokenWithAnEmptyRoutesClaim() throws Exception {
		String token = hsTokenWithClaim("routes", java.util.List.of());

		assertUnauthorized(Constants.JWT_ROUTE_NOT_ALLOWED_MESSAGE, () -> validator.validate(token, hsConfig, ROUTE));
	}

	@Test
	public void rejectsATokenWithAMalformedRoutesClaim() throws Exception {
		String token = hsTokenWithClaim("routes", "project-a");

		assertUnauthorized(Constants.JWT_MALFORMED_MESSAGE, () -> validator.validate(token, hsConfig, ROUTE));
	}

	@Test
	public void aTokenWithoutTheRoutesClaimIsNotRestrictedToRoutes() throws Exception {
		// Tokens of any other issuer carry no such claim: the key of the route is their only restriction
		String token = hsToken(in(300));

		assertDoesNotThrow(() -> validator.validate(token, hsConfig, "any-route"));
	}

	@Test
	public void acceptsValidHs256Token() throws Exception {
		String token = hsToken(in(300));
		assertDoesNotThrow(() -> validator.validate(token, hsConfig, ROUTE));
	}

	@Test
	public void acceptsValidRs256Token() throws Exception {
		String pem = "-----BEGIN PUBLIC KEY-----\n"
				+ Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(rsaKeys.getPublic().getEncoded())
				+ "\n-----END PUBLIC KEY-----";
		RouteSecurityConfigDto config = new RouteSecurityConfigDto(AuthMode.JWT, JwtAlgorithm.RS256, pem);
		String token = token(JWSAlgorithm.RS256, new RSASSASigner((RSAPrivateKey) rsaKeys.getPrivate()), in(300),
				null);

		assertDoesNotThrow(() -> validator.validate(token, config, ROUTE));
	}

	@Test
	public void rejectsRs256TokenSignedWithAnotherKey() throws Exception {
		KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
		generator.initialize(2048);
		KeyPair other = generator.generateKeyPair();
		String pem = Base64.getEncoder().encodeToString(((RSAPublicKey) rsaKeys.getPublic()).getEncoded());
		RouteSecurityConfigDto config = new RouteSecurityConfigDto(AuthMode.JWT, JwtAlgorithm.RS256, pem);
		String token = token(JWSAlgorithm.RS256, new RSASSASigner((RSAPrivateKey) other.getPrivate()), in(300), null);

		assertUnauthorized(Constants.JWT_SIGNATURE_INVALID_MESSAGE, () -> validator.validate(token, config, ROUTE));
	}

	@Test
	public void rejectsExpiredToken() throws Exception {
		String token = hsToken(in(-3600));
		assertUnauthorized(Constants.JWT_EXPIRED_MESSAGE, () -> validator.validate(token, hsConfig, ROUTE));
	}

	@Test
	public void toleratesSmallClockSkew() throws Exception {
		String token = hsToken(in(-10));
		assertDoesNotThrow(() -> validator.validate(token, hsConfig, ROUTE));
	}

	@Test
	public void rejectsTokenWithoutExpiration() throws Exception {
		String token = hsToken(null);
		assertUnauthorized(Constants.JWT_EXPIRATION_MISSING_MESSAGE, () -> validator.validate(token, hsConfig, ROUTE));
	}

	@Test
	public void rejectsTokenNotValidYet() throws Exception {
		String token = token(JWSAlgorithm.HS256, new MACSigner(SECRET.getBytes()), in(600), in(300));
		assertUnauthorized(Constants.JWT_NOT_YET_VALID_MESSAGE, () -> validator.validate(token, hsConfig, ROUTE));
	}

	@Test
	public void rejectsTamperedSignature() throws Exception {
		String token = token(JWSAlgorithm.HS256, new MACSigner("another-secret-another-secret-another"
				.getBytes()), in(300), null);
		assertUnauthorized(Constants.JWT_SIGNATURE_INVALID_MESSAGE, () -> validator.validate(token, hsConfig, ROUTE));
	}

	@Test
	public void rejectsTokenWithDifferentAlgorithmThanTheRoute() throws Exception {
		String longSecret = SECRET + SECRET; // HS384 needs a secret of at least 384 bits
		String token = token(JWSAlgorithm.HS384, new MACSigner(longSecret.getBytes()), in(300), null);
		assertUnauthorized(Constants.JWT_ALGORITHM_NOT_ALLOWED_MESSAGE, () -> validator.validate(token, hsConfig, ROUTE));
	}

	@Test
	public void rejectsUnsignedToken() {
		String unsigned = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\"}".getBytes())
				+ "." + Base64.getUrlEncoder().withoutPadding().encodeToString("{\"exp\":9999999999}".getBytes())
				+ ".";
		assertUnauthorized(Constants.JWT_MALFORMED_MESSAGE, () -> validator.validate(unsigned, hsConfig, ROUTE));
	}

	@Test
	public void rejectsMalformedToken() {
		assertUnauthorized(Constants.JWT_MALFORMED_MESSAGE, () -> validator.validate("not-a-jwt", hsConfig, ROUTE));
	}

	@Test
	public void failsWithServerErrorWhenRouteHasNoKey() throws Exception {
		String token = hsToken(in(300));
		RouteSecurityConfigDto config = new RouteSecurityConfigDto(AuthMode.JWT, JwtAlgorithm.HS256, null);

		ServicioException ex = assertThrows(ServicioException.class, () -> validator.validate(token, config, ROUTE));

		assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, ex.getStatus());
	}

}
