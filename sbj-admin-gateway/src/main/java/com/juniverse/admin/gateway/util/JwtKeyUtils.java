package com.juniverse.admin.gateway.util;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

import com.juniverse.admin.gateway.enums.JwtAlgorithm;

/**
 * Validates the keys stored for JWT verification, with the same rules that
 * sbj-gateway applies when it uses them.
 *
 * @author Java Universe
 */
public final class JwtKeyUtils {

	/**
	 * Instantiates a new JWT key utils. Not intended to be instantiated.
	 */
	private JwtKeyUtils() {
		throw new UnsupportedOperationException("Utility class");
	}

	/**
	 * Checks whether a key can be used with an algorithm.
	 *
	 * @param algorithm the algorithm
	 * @param key       the HS256 secret or the PEM encoded RS256 public key
	 * @return {@code true} if the key is valid
	 */
	public static boolean isValid(JwtAlgorithm algorithm, String key) {
		if (algorithm == null || key == null || key.isBlank()) {
			return false;
		}
		return switch (algorithm) {
		case HS256 -> key.getBytes(StandardCharsets.UTF_8).length >= Constants.HS256_MIN_SECRET_BYTES;
		case RS256 -> isValidRsaPublicKey(key);
		};
	}

	/**
	 * Checks that a PEM text is an X.509 RSA public key that is big enough.
	 *
	 * @param pem the PEM text
	 * @return {@code true} if valid
	 */
	private static boolean isValidRsaPublicKey(String pem) {
		try {
			String base64 = pem.replaceAll("-----(BEGIN|END) PUBLIC KEY-----", "").replaceAll("\\s", "");
			byte[] der = Base64.getDecoder().decode(base64);
			RSAPublicKey publicKey = (RSAPublicKey) KeyFactory.getInstance("RSA")
					.generatePublic(new X509EncodedKeySpec(der));
			return publicKey.getModulus().bitLength() >= Constants.RS256_MIN_KEY_BITS;
		} catch (GeneralSecurityException | IllegalArgumentException | ClassCastException e) {
			return false;
		}
	}

}
