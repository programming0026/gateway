package com.juniverse.gateway.service;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.text.ParseException;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.juniverse.gateway.dto.RouteSecurityConfigDto;
import com.juniverse.gateway.enums.JwtAlgorithm;
import com.juniverse.gateway.exception.ServicioException;
import com.juniverse.gateway.util.Constants;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import lombok.extern.slf4j.Slf4j;

/**
 * {@link JwtValidator} based on Nimbus JOSE + JWT. The algorithm is taken from
 * the route configuration and the token header must match it, which prevents
 * algorithm confusion attacks (including {@code alg=none}). The token must
 * carry an {@code exp} claim; {@code nbf} is checked when present.
 *
 * @author Java Universe
 */
@Service
@Slf4j
public class NimbusJwtValidatorImpl implements JwtValidator {

	/** The clock. */
	private final Clock clock;

	/** Tolerated clock difference, in seconds, for the time claims. */
	private final long clockSkewSeconds;

	/**
	 * Instantiates a new JWT validator.
	 *
	 * @param clock            the clock
	 * @param clockSkewSeconds the tolerated clock difference in seconds
	 */
	public NimbusJwtValidatorImpl(Clock clock,
			@Value("${gateway.security.jwt-clock-skew-seconds:30}") long clockSkewSeconds) {
		this.clock = clock;
		this.clockSkewSeconds = clockSkewSeconds;
	}

	/**
	 * Validates the JWT.
	 *
	 * @param token  the compact serialized JWT
	 * @param config the route configuration
	 */
	@Override
	public void validate(String token, RouteSecurityConfigDto config, String routeName) {
		if (config.jwtAlgorithm() == null || !StringUtils.hasText(config.jwtKey())) {
			log.error("The route has a JWT mode but no JWT algorithm or key is configured");
			throw new ServicioException(Constants.AUTH_CONFIG_ERROR_MESSAGE, HttpStatus.INTERNAL_SERVER_ERROR);
		}

		SignedJWT jwt = parse(token);
		JWSAlgorithm expected = toJwsAlgorithm(config.jwtAlgorithm());
		if (!expected.equals(jwt.getHeader().getAlgorithm())) {
			throw unauthorized(Constants.JWT_ALGORITHM_NOT_ALLOWED_MESSAGE);
		}

		verifySignature(jwt, createVerifier(config));
		verifyTimeClaims(jwt);
		verifyRoutes(jwt, routeName);
	}

	/**
	 * Verifies that the token is meant for the route that is being called. Authorization servers
	 * that issue tokens for several routes with the same key (sbj-gateway-security) list the routes
	 * of the client in the {@code routes} claim; without this check a token issued for one route
	 * would work on every other route that trusts the same key. A token without the claim (any other
	 * issuer) is not affected: for those the key of the route is the only restriction.
	 *
	 * @param jwt       the JWT
	 * @param routeName the name of the route that is being called
	 */
	private void verifyRoutes(SignedJWT jwt, String routeName) {
		try {
			List<String> routes = jwt.getJWTClaimsSet().getStringListClaim(Constants.JWT_ROUTES_CLAIM);
			if (routes != null && !routes.contains(routeName)) {
				throw unauthorized(Constants.JWT_ROUTE_NOT_ALLOWED_MESSAGE);
			}
		} catch (ParseException e) {
			throw unauthorized(Constants.JWT_MALFORMED_MESSAGE);
		}
	}

	/**
	 * Parses the token.
	 *
	 * @param token the token
	 * @return the signed JWT
	 */
	private SignedJWT parse(String token) {
		try {
			return SignedJWT.parse(token);
		} catch (ParseException e) {
			throw unauthorized(Constants.JWT_MALFORMED_MESSAGE);
		}
	}

	/**
	 * Verifies the signature.
	 *
	 * @param jwt      the JWT
	 * @param verifier the verifier
	 */
	private void verifySignature(SignedJWT jwt, JWSVerifier verifier) {
		try {
			if (!jwt.verify(verifier)) {
				throw unauthorized(Constants.JWT_SIGNATURE_INVALID_MESSAGE);
			}
		} catch (JOSEException e) {
			throw unauthorized(Constants.JWT_SIGNATURE_INVALID_MESSAGE);
		}
	}

	/**
	 * Verifies the expiration and not-before claims.
	 *
	 * @param jwt the JWT
	 */
	private void verifyTimeClaims(SignedJWT jwt) {
		JWTClaimsSet claims;
		try {
			claims = jwt.getJWTClaimsSet();
		} catch (ParseException e) {
			throw unauthorized(Constants.JWT_MALFORMED_MESSAGE);
		}

		Instant now = clock.instant();
		Date expiration = claims.getExpirationTime();
		if (expiration == null) {
			throw unauthorized(Constants.JWT_EXPIRATION_MISSING_MESSAGE);
		}
		if (expiration.toInstant().plusSeconds(clockSkewSeconds).isBefore(now)) {
			throw unauthorized(Constants.JWT_EXPIRED_MESSAGE);
		}
		Date notBefore = claims.getNotBeforeTime();
		if (notBefore != null && notBefore.toInstant().minusSeconds(clockSkewSeconds).isAfter(now)) {
			throw unauthorized(Constants.JWT_NOT_YET_VALID_MESSAGE);
		}
	}

	/**
	 * Creates the verifier for the configured algorithm and key.
	 *
	 * @param config the route configuration
	 * @return the verifier
	 */
	private JWSVerifier createVerifier(RouteSecurityConfigDto config) {
		try {
			return switch (config.jwtAlgorithm()) {
			case HS256 -> new MACVerifier(config.jwtKey().getBytes(java.nio.charset.StandardCharsets.UTF_8));
			case RS256 -> new RSASSAVerifier(parsePublicKey(config.jwtKey()));
			};
		} catch (JOSEException | GeneralSecurityException | IllegalArgumentException e) {
			log.error("The JWT key configured for the route is not valid", e);
			throw new ServicioException(Constants.AUTH_CONFIG_ERROR_MESSAGE, HttpStatus.INTERNAL_SERVER_ERROR, e);
		}
	}

	/**
	 * Parses a PEM encoded X.509 RSA public key.
	 *
	 * @param pem the PEM text
	 * @return the public key
	 * @throws GeneralSecurityException if the key is not valid
	 */
	private RSAPublicKey parsePublicKey(String pem) throws GeneralSecurityException {
		String base64 = pem.replaceAll("-----(BEGIN|END) PUBLIC KEY-----", "").replaceAll("\\s", "");
		byte[] der = Base64.getDecoder().decode(base64);
		return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
	}

	/**
	 * Maps the configured algorithm to the Nimbus one.
	 *
	 * @param algorithm the configured algorithm
	 * @return the Nimbus algorithm
	 */
	private JWSAlgorithm toJwsAlgorithm(JwtAlgorithm algorithm) {
		return switch (algorithm) {
		case HS256 -> JWSAlgorithm.HS256;
		case RS256 -> JWSAlgorithm.RS256;
		};
	}

	/**
	 * Builds a 401 exception.
	 *
	 * @param message the message
	 * @return the exception
	 */
	private ServicioException unauthorized(String message) {
		return new ServicioException(message, HttpStatus.UNAUTHORIZED);
	}

}
