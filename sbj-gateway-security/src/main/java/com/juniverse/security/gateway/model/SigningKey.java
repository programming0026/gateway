package com.juniverse.security.gateway.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * RSA key pair that signs the access tokens. The private key is stored encrypted.
 *
 * @author Java Universe
 */
@Entity
@Table(name = "security_signing_key")
@Getter
@Setter
@NoArgsConstructor
public class SigningKey extends AuditableEntity {

	/** The key id (the kid header of the tokens). */
	@Id
	@Column(name = "kid")
	private String keyId;

	/** The X.509 public key, Base64 encoded. */
	@Column(name = "public_key", nullable = false, columnDefinition = "TEXT")
	private String publicKey;

	/** The PKCS#8 private key, encrypted (hex). */
	@Column(name = "private_key_encrypted", nullable = false, columnDefinition = "TEXT")
	private String privateKeyEncrypted;

	/** The salt of the encryption (hex). */
	@Column(name = "salt", nullable = false)
	private String salt;

	/** Whether the key signs new tokens. */
	@Column(name = "active", nullable = false)
	private boolean active = true;

}
