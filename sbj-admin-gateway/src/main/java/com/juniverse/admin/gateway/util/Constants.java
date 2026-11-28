package com.juniverse.admin.gateway.util;

/**
 * Application-wide constants shared across several classes.
 *
 * @author Java Universe
 */
public final class Constants {

	/** Base path of the administration API. */
	public static final String API_BASE_PATH = "/api/admin/gateway";

	/** Path of the routes resource. */
	public static final String ROUTES_PATH = API_BASE_PATH + "/routes";

	/** Path of the IP range rules resource. */
	public static final String IP_RANGE_RULES_PATH = API_BASE_PATH + "/ip-range-rules";

	/** Path of the rate limits resource. */
	public static final String RATE_LIMITS_PATH = API_BASE_PATH + "/rate-limits";

	/** Path of the route security resource. */
	public static final String ROUTE_SECURITIES_PATH = API_BASE_PATH + "/route-securities";

	/** Path of the API keys resource. */
	public static final String API_KEYS_PATH = API_BASE_PATH + "/api-keys";

	/** Path of the required headers resource. */
	public static final String REQUIRED_HEADERS_PATH = API_BASE_PATH + "/required-headers";

	/** Name of the HTTP Basic security scheme in the OpenAPI document. */
	public static final String BASIC_AUTH_SCHEME = "basicAuth";

	/** Default page number (as text, for annotations). */
	public static final String DEFAULT_PAGE = "0";

	/** Default page size (as text, for annotations). */
	public static final String DEFAULT_PAGE_SIZE = "20";

	/** Maximum page size. */
	public static final int MAX_PAGE_SIZE = 100;

	/** Prefix of the generated API keys. */
	public static final String API_KEY_PREFIX = "sbj_";

	/** Number of random bytes of a generated API key. */
	public static final int API_KEY_RANDOM_BYTES = 32;

	/** Minimum length of an HS256 secret, in bytes. */
	public static final int HS256_MIN_SECRET_BYTES = 32;

	/** Minimum size of an RS256 public key, in bits. */
	public static final int RS256_MIN_KEY_BITS = 2048;

	/** Entity label: route. */
	public static final String ROUTE_LABEL = "Route";

	/** Entity label: IP range rule. */
	public static final String IP_RANGE_RULE_LABEL = "IP range rule";

	/** Path of the audit log. */
	public static final String AUDIT_LOGS_PATH = API_BASE_PATH + "/audit-logs";

	/** Name recorded when the user of a change is not known. */
	public static final String UNKNOWN_ACTOR = "unknown";

	/** Path of the CORS rules. */
	public static final String CORS_RULES_PATH = API_BASE_PATH + "/cors-rules";

	/** Entity label: CORS rule. */
	public static final String CORS_RULE_LABEL = "CORS rule";

	/** Message: a route already has a CORS rule. */
	public static final String CORS_RULE_EXISTS_FORMAT = "The route '%s' already has a CORS rule";

	/** Message: the rule for every route already exists. */
	public static final String CORS_GLOBAL_RULE_EXISTS_MESSAGE = "The CORS rule for every route already exists";

	/** Path of the OpenAPI import. */
	public static final String OPENAPI_IMPORTS_PATH = API_BASE_PATH + "/openapi-imports";

	/** Path of the OpenAPI preview (it changes nothing, so it is not audited). */
	public static final String OPENAPI_PREVIEWS_PATH = API_BASE_PATH + "/openapi-previews";

	/** Most routes one import may create. */
	public static final int OPENAPI_MAX_ROUTES = 200;

	/** Most bytes of a downloaded document. */
	public static final int OPENAPI_MAX_BYTES = 5_000_000;

	/** Message: the URL of the document is not valid. */
	public static final String OPENAPI_URL_INVALID_MESSAGE = "The URL must be an http or https address without credentials";

	/** Message: the host of the URL cannot be resolved. */
	public static final String OPENAPI_HOST_UNKNOWN_MESSAGE = "The host of the URL could not be resolved";

	/** Message: the host of the URL is not allowed. */
	public static final String OPENAPI_HOST_NOT_ALLOWED_MESSAGE = "The host of the URL is not allowed: private, loopback and "
			+ "link-local addresses need admin.openapi.allow-private-hosts=true (link-local ones are never allowed)";

	/** Message: the document could not be downloaded. */
	public static final String OPENAPI_DOWNLOAD_FAILED_FORMAT = "The document could not be downloaded (%s)";

	/** Message: the document is too big. */
	public static final String OPENAPI_TOO_BIG_MESSAGE = "The document is bigger than 5 MB";

	/** Message: the text is not an OpenAPI document. */
	public static final String OPENAPI_NOT_VALID_MESSAGE = "The text is not a valid OpenAPI (3.x) or Swagger (2.0) document in JSON or YAML";

	/** Message: the target service is missing. */
	public static final String OPENAPI_TARGET_REQUIRED_MESSAGE = "The document has no absolute server: send targetUri (e.g. http://orders:8080)";

	/** Message: the target service is not valid. */
	public static final String OPENAPI_TARGET_INVALID_MESSAGE = "targetUri must be an http or https address";

	/** Message: the prefix is not valid. */
	public static final String OPENAPI_PREFIX_INVALID_MESSAGE = "routePrefix must look like /orders (letters, digits, dots, dashes and underscores)";

	/** Message: the route would match every path. */
	public static final String OPENAPI_PREFIX_REQUIRED_MESSAGE = "routePrefix is required: without it (and without a base path in the server) the route would match every path";

	/** Message: the document has no operations. */
	public static final String OPENAPI_NO_OPERATIONS_MESSAGE = "The document has no operations to import";

	/** Message: too many routes. */
	public static final String OPENAPI_TOO_MANY_ROUTES_FORMAT = "The import would create %d routes; the limit is %d. Use PER_API or split the document";

	/** Name recorded for resources the audit log does not record. */
	public static final String AUDIT_IGNORED_RESOURCE_PREVIEWS = "openapi-previews";

	/** Message: two endpoints of a route are the same. */
	public static final String ROUTE_ENDPOINT_DUPLICATED_FORMAT = "The endpoint '%s' is listed twice with the same methods";

	/** Message: the paths of the endpoints do not fit the path of the route. */
	public static final String ROUTE_ENDPOINTS_TOO_LONG_MESSAGE = "The prefix and the paths of the endpoints are too long (255 characters in total)";

	/** Entity label: rate limit. */
	public static final String RATE_LIMIT_LABEL = "Rate limit";

	/** Entity label: route security. */
	public static final String ROUTE_SECURITY_LABEL = "Route security";

	/** Entity label: API key. */
	public static final String API_KEY_LABEL = "API key";

	/** Entity label: required header. */
	public static final String REQUIRED_HEADER_LABEL = "Required header";

	/** Message format: resource not found. */
	public static final String NOT_FOUND_FORMAT = "%s not found with id %d";

	/** Message format: the referenced route does not exist. */
	public static final String ROUTE_DOES_NOT_EXIST_FORMAT = "The route '%s' does not exist";

	/** Message format: the route name is already used. */
	public static final String ROUTE_NAME_EXISTS_FORMAT = "A route named '%s' already exists";

	/** Message format: the route is referenced by other rules. */
	public static final String ROUTE_IN_USE_FORMAT =
			"The route '%s' is referenced by other rules and cannot be renamed or deleted";

	/** Message format: the route already has this kind of configuration. */
	public static final String ROUTE_SETTING_EXISTS_FORMAT = "The route '%s' already has a %s";

	/** Message: JWT settings are missing. */
	public static final String JWT_SETTINGS_REQUIRED_MESSAGE =
			"A JWT algorithm and key are required for the JWT authentication modes";

	/** Message: the HS256 secret is not valid. */
	public static final String JWT_HS256_KEY_INVALID_MESSAGE =
			"The HS256 key must be a secret of your own with at least 32 characters";

	/** Message: the RS256 key is not valid. */
	public static final String JWT_RS256_KEY_INVALID_MESSAGE = "The RS256 key must be the RSA PUBLIC key of whoever "
			+ "issues the tokens, in PEM format (-----BEGIN PUBLIC KEY-----) and of at least 2048 bits. "
			+ "A secret that you make up only works with HS256";

	/** Message: the request body cannot be read. */
	public static final String MALFORMED_BODY_MESSAGE = "The request body is missing or malformed";

	/** Message: the request is not valid. */
	public static final String VALIDATION_FAILED_MESSAGE = "The request is not valid";

	/** Message: a database constraint was violated. */
	public static final String DATA_INTEGRITY_MESSAGE = "The operation violates a data integrity constraint";

	/** Message: the credentials are missing or wrong. */
	public static final String UNAUTHORIZED_MESSAGE = "Authentication is required: send the administrator credentials (HTTP Basic)";

	/** Message: the user is not allowed to do it. */
	public static final String FORBIDDEN_MESSAGE = "Access denied";

	/** Message: unexpected error. */
	public static final String INTERNAL_ERROR_MESSAGE = "Unexpected internal error";

	/** Message of the CIDR validation. */
	public static final String INVALID_CIDR_MESSAGE = "must be an IPv4/IPv6 address or CIDR range (e.g. 10.0.0.0/8)";

	/** Message of the regular expression validation. */
	public static final String INVALID_REGEX_MESSAGE = "must be a valid regular expression";

	/** Path of the users of the console. */
	public static final String USERS_PATH = API_BASE_PATH + "/users";

	/** Path (under the users) to read the signed in user. */
	public static final String CURRENT_USER_PATH = USERS_PATH + "/me";

	/** Path (under the users) to change a password without being signed in. */
	public static final String CHANGE_PASSWORD_PATH = USERS_PATH + "/change-password";

	/** Label of a user in the messages. */
	public static final String USER_LABEL = "User";

	/** Shortest sign in name. */
	public static final int USERNAME_MIN_LENGTH = 3;

	/** Longest sign in name. */
	public static final int USERNAME_MAX_LENGTH = 100;

	/** Shortest password. */
	public static final int PASSWORD_MIN_LENGTH = 8;

	/** Longest password (BCrypt ignores what follows the first 72 bytes). */
	public static final int PASSWORD_MAX_LENGTH = 72;

	/** Characters allowed in a sign in name. */
	public static final String USERNAME_PATTERN = "^[A-Za-z0-9._@-]+$";

	/** Message of the sign in name validation. */
	public static final String USERNAME_PATTERN_MESSAGE =
			"must contain only letters, digits, dots, underscores, hyphens and @";

	/** Message: the sign in name is already used. */
	public static final String USERNAME_TAKEN_MESSAGE = "A user with that name already exists";

	/** Message: a password is required to create a user. */
	public static final String PASSWORD_REQUIRED_MESSAGE = "A password is required to create a user";

	/** Message: the last administrator cannot be removed or demoted. */
	public static final String LAST_ADMIN_MESSAGE =
			"There must always be at least one active administrator";

	/** Message: users cannot delete or deactivate themselves. */
	public static final String OWN_USER_MESSAGE = "You cannot delete or deactivate your own user";

	/** Message: the user name or the current password is wrong (the same for both, on purpose). */
	public static final String INVALID_CREDENTIALS_MESSAGE = "The user or the current password is not valid";

	/** Message format: too many failed attempts, with the minutes left. */
	public static final String LOCKED_MESSAGE_FORMAT =
			"Too many failed attempts. Try again in %d minute(s)";

	/** Prefix of a stored secret that is encrypted (version 1 of the format). */
	public static final String ENCRYPTED_SECRET_PREFIX = "enc:v1:";

	/** Transformation used to encrypt the secrets: AES with GCM, which also detects changes. */
	public static final String SECRET_CIPHER_TRANSFORMATION = "AES/GCM/NoPadding";

	/** Algorithm of the encryption key. */
	public static final String SECRET_KEY_ALGORITHM = "AES";

	/** Function that turns the password into the key. */
	public static final String SECRET_KEY_DERIVATION = "PBKDF2WithHmacSHA256";

	/** Rounds of the key derivation. */
	public static final int SECRET_KEY_ITERATIONS = 120_000;

	/** Size of the encryption key in bits. */
	public static final int SECRET_KEY_BITS = 256;

	/**
	 * Salt of the key derivation. It is a public label that separates this use of the password from any other:
	 * what protects the secrets is the password, which is not stored.
	 */
	public static final String SECRET_KEY_SALT = "sbj-gateway/route-security/jwt-key/v1";

	/** Bytes of the random initialization vector of every encryption. */
	public static final int SECRET_IV_BYTES = 12;

	/** Bits of the authentication tag. */
	public static final int SECRET_TAG_BITS = 128;

	/** Message: the password that encrypts the JWT keys is missing. */
	public static final String JWT_KEY_PASSWORD_MISSING_MESSAGE =
			"The password that encrypts the JWT keys is not configured: set JWT_KEY_ENCRYPTION_PASSWORD";

	/** Message: a secret could not be encrypted. */
	public static final String SECRET_CANNOT_BE_ENCRYPTED_MESSAGE = "The secret could not be encrypted";

	/** Message: a stored secret could not be decrypted. */
	public static final String SECRET_CANNOT_BE_DECRYPTED_MESSAGE =
			"A stored secret could not be decrypted: JWT_KEY_ENCRYPTION_PASSWORD is not the one it was encrypted with";

	/** Message: the new password is the current one. */
	public static final String SAME_PASSWORD_MESSAGE = "The new password must be different from the current one";

	/** Message: the first administrator cannot be created. */
	public static final String ADMIN_NOT_CONFIGURED_MESSAGE =
			"There are no users and the administrator credentials are not configured: set ADMIN_USER and ADMIN_PASSWORD";

	/**
	 * Instantiates a new constants class. Not intended to be instantiated.
	 */
	private Constants() {
		throw new UnsupportedOperationException("Utility class");
	}

}
