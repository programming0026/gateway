package com.juniverse.admin.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Base64;

import org.junit.jupiter.api.Test;

import com.juniverse.admin.gateway.util.Constants;

/**
 * Unit tests for {@link AesGcmSecretCipher}.
 */
public class AesGcmSecretCipherTest {

	private static final String PASSWORD = "the-password-of-the-keys";

	private static final String HS256_SECRET = "0123456789-0123456789-0123456789-ab";

	private static final String PEM = "-----BEGIN PUBLIC KEY-----\nMIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAsJRWOgr3Nyh2PrDMsSFr\n-----END PUBLIC KEY-----";

	private final AesGcmSecretCipher cipher = new AesGcmSecretCipher(PASSWORD);

	@Test
	public void givesBackWhatWasEncrypted() {
		assertEquals(HS256_SECRET, cipher.decrypt(cipher.encrypt(HS256_SECRET)));
		assertEquals(PEM, cipher.decrypt(cipher.encrypt(PEM)));
		assertEquals("clave-con-ñ-y-€", cipher.decrypt(cipher.encrypt("clave-con-ñ-y-€")));
	}

	@Test
	public void theStoredTextDoesNotShowTheSecret() {
		String stored = cipher.encrypt(HS256_SECRET);

		assertTrue(stored.startsWith("enc:v1:"));
		assertFalse(stored.contains(HS256_SECRET));
		assertFalse(new String(Base64.getDecoder().decode(stored.substring("enc:v1:".length())),
				java.nio.charset.StandardCharsets.ISO_8859_1).contains("0123456789"));
		assertTrue(cipher.isEncrypted(stored));
	}

	@Test
	public void theSameSecretGivesADifferentTextEveryTime() {
		assertNotEquals(cipher.encrypt(HS256_SECRET), cipher.encrypt(HS256_SECRET));
	}

	@Test
	public void aTextThatIsNotEncryptedPassesThroughSoOldRowsKeepWorking() {
		assertFalse(cipher.isEncrypted(HS256_SECRET));
		assertFalse(cipher.isEncrypted(null));
		assertEquals(HS256_SECRET, cipher.decrypt(HS256_SECRET));
		assertEquals(null, cipher.decrypt(null));
	}

	@Test
	public void anotherPasswordCannotReadIt() {
		String stored = cipher.encrypt(HS256_SECRET);

		IllegalStateException error = assertThrows(IllegalStateException.class,
				() -> new AesGcmSecretCipher("another-password").decrypt(stored));

		assertEquals(Constants.SECRET_CANNOT_BE_DECRYPTED_MESSAGE, error.getMessage());
		assertFalse(error.getMessage().contains(HS256_SECRET));
	}

	@Test
	public void aChangedTextIsDetected() {
		byte[] joined = Base64.getDecoder().decode(cipher.encrypt(HS256_SECRET).substring("enc:v1:".length()));
		joined[joined.length - 1] ^= 1;
		String tampered = "enc:v1:" + Base64.getEncoder().encodeToString(joined);

		assertThrows(IllegalStateException.class, () -> cipher.decrypt(tampered));
		assertThrows(IllegalStateException.class, () -> cipher.decrypt("enc:v1:not-base64-%%%"));
		assertThrows(IllegalStateException.class, () -> cipher.decrypt("enc:v1:"));
	}

	@Test
	public void doesNotStartWithoutAPassword() {
		for (String password : new String[] { null, "", "   " }) {
			IllegalStateException error = assertThrows(IllegalStateException.class, () -> new AesGcmSecretCipher(password));
			assertEquals(Constants.JWT_KEY_PASSWORD_MISSING_MESSAGE, error.getMessage());
		}
	}

}
