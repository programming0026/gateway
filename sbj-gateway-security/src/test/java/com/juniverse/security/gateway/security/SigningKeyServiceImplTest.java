package com.juniverse.security.gateway.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Base64;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.juniverse.security.gateway.model.SigningKey;
import com.juniverse.security.gateway.repository.SigningKeyRepository;
import com.juniverse.security.gateway.util.Constants;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

/**
 * Unit tests for {@link SigningKeyServiceImpl}.
 */
public class SigningKeyServiceImplTest {

	private static final String PASSWORD = "a-strong-password";

	private SigningKey createdBy(SigningKeyRepository repository) {
		when(repository.findFirstByActiveTrueOrderByCreationDatetimeDesc()).thenReturn(Optional.empty());
		when(repository.saveAndFlush(any(SigningKey.class))).thenAnswer(invocation -> invocation.getArgument(0));
		new SigningKeyServiceImpl(repository, PASSWORD);
		ArgumentCaptor<SigningKey> captor = ArgumentCaptor.forClass(SigningKey.class);
		verify(repository).saveAndFlush(captor.capture());
		return captor.getValue();
	}

	@Test
	public void generatesAndStoresAKeyThePrivatePartEncrypted() {
		SigningKey stored = createdBy(mock(SigningKeyRepository.class));

		assertEquals(Constants.FIRST_KEY_ID, stored.getKeyId());
		assertTrue(stored.isActive());
		assertNotNull(stored.getSalt());
		// The stored private key is ciphertext: it is not valid Base64 PKCS#8 any more
		String encrypted = stored.getPrivateKeyEncrypted();
		assertFalse(encrypted.isBlank());
		assertThrows(Exception.class, () -> java.security.KeyFactory.getInstance("RSA")
				.generatePrivate(new java.security.spec.PKCS8EncodedKeySpec(Base64.getDecoder().decode(encrypted))));
	}

	@Test
	public void restartsWithTheSameKey() {
		SigningKeyRepository repository = mock(SigningKeyRepository.class);
		SigningKey stored = createdBy(repository);
		when(repository.findFirstByActiveTrueOrderByCreationDatetimeDesc()).thenReturn(Optional.of(stored));

		SigningKeyServiceImpl first = new SigningKeyServiceImpl(repository, PASSWORD);
		SigningKeyServiceImpl second = new SigningKeyServiceImpl(repository, PASSWORD);

		assertEquals(first.publicKeyPem(), second.publicKeyPem());
		assertEquals(stored.getKeyId(), second.keyId());
		// Existing key: nothing new was saved by these two instances
		verify(repository).saveAndFlush(any());
	}

	@Test
	public void theDecryptedKeySignsTokensThatThePublishedPublicKeyVerifies() throws Exception {
		SigningKeyRepository repository = mock(SigningKeyRepository.class);
		SigningKey stored = createdBy(repository);
		when(repository.findFirstByActiveTrueOrderByCreationDatetimeDesc()).thenReturn(Optional.of(stored));
		SigningKeyServiceImpl service = new SigningKeyServiceImpl(repository, PASSWORD);

		SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256),
				new JWTClaimsSet.Builder().subject("x").build());
		jwt.sign(new RSASSASigner(service.signingKey().toPrivateKey()));

		assertTrue(jwt.verify(new RSASSAVerifier(service.publicKey())));
		assertTrue(service.publicKeyPem().startsWith("-----BEGIN PUBLIC KEY-----\n"));
		assertTrue(service.publicKeyPem().endsWith("\n-----END PUBLIC KEY-----"));
		assertEquals(2048, service.publicKey().getModulus().bitLength());
		assertEquals(Constants.FIRST_KEY_ID, service.signingKey().getKeyID());
	}

	@Test
	public void cannotBeReadWithAnotherPassword() {
		SigningKeyRepository repository = mock(SigningKeyRepository.class);
		SigningKey stored = createdBy(repository);
		when(repository.findFirstByActiveTrueOrderByCreationDatetimeDesc()).thenReturn(Optional.of(stored));

		IllegalStateException ex = assertThrows(IllegalStateException.class,
				() -> new SigningKeyServiceImpl(repository, "another-password"));

		assertTrue(ex.getMessage().contains("SIGNING_KEY_PASSWORD"));
	}

	@Test
	public void refusesToStartWithoutAPassword() {
		SigningKeyRepository repository = mock(SigningKeyRepository.class);

		assertThrows(IllegalStateException.class, () -> new SigningKeyServiceImpl(repository, " "));
		verify(repository, never()).saveAndFlush(any());
	}

}
