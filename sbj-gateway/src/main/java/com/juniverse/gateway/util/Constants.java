package com.juniverse.gateway.util;

import org.springframework.core.Ordered;

/**
 * Application-wide constants shared across several classes.
 *
 * @author Java Universe
 */
public final class Constants {

	/** Error message returned when the IP validation cannot be completed. */
	public static final String IP_VALIDATION_ERROR_MESSAGE = "Unable to validate the client IP address";

	/** Message returned while the circuit breaker of a route is open. */
	public static final String SERVICE_UNAVAILABLE_MESSAGE = "The service is temporarily unavailable";

	/** Message returned when a protected call takes too long. */
	public static final String SERVICE_TIMEOUT_MESSAGE = "The service did not answer in time";

	/** Generic message returned for unexpected errors. */
	public static final String INTERNAL_ERROR_MESSAGE = "Unexpected internal error";

	/** Header added by proxies and load balancers with the client address chain. */
	public static final String X_FORWARDED_FOR_HEADER = "X-Forwarded-For";

	/** Separator used by the X-Forwarded-For header. */
	public static final String FORWARDED_FOR_SEPARATOR = ",";

	/** Error message returned when the rate limit is exceeded. */
	public static final String RATE_LIMIT_EXCEEDED_MESSAGE = "Too many requests: the rate limit has been exceeded";

	/** Prefix of the Redis keys used by the rate limiter. */
	public static final String RATE_LIMIT_KEY_PREFIX = "gateway_rate_limiter";

	/** Classpath location of the token bucket Lua script. */
	public static final String RATE_LIMIT_SCRIPT_PATH = "scripts/request_rate_limiter.lua";

	/** Number of tokens consumed by each request. */
	public static final int RATE_LIMIT_REQUESTED_TOKENS = 1;

	/** Seconds a failed configuration load is cached before retrying. */
	public static final long CONFIG_CACHE_ERROR_TTL_SECONDS = 5;

	/** Response header with the remaining tokens. */
	public static final String RATE_LIMIT_REMAINING_HEADER = "X-RateLimit-Remaining";

	/** Response header with the replenish rate. */
	public static final String RATE_LIMIT_REPLENISH_RATE_HEADER = "X-RateLimit-Replenish-Rate";

	/** Response header with the burst capacity. */
	public static final String RATE_LIMIT_BURST_CAPACITY_HEADER = "X-RateLimit-Burst-Capacity";

	/** Scope key used by rules that apply to every route. */
	public static final String GLOBAL_SCOPE = "";

	/** Message returned when the client IP address is outside the allowed ranges or inside a denied one. */
	public static final String IP_NOT_ALLOWED_MESSAGE = "Access denied: the client IP address is not allowed";

	/** Message returned when the required headers cannot be validated. */
	public static final String HEADER_VALIDATION_ERROR_MESSAGE = "Unable to validate the request headers";

	/** Message format returned when a required header is missing. */
	public static final String HEADER_MISSING_MESSAGE_FORMAT = "Missing required header: %s";

	/** Message format returned when a required header has an invalid value. */
	public static final String HEADER_INVALID_MESSAGE_FORMAT = "Invalid value for header: %s";

	/** Maximum length of a header value that is matched against a regular expression. */
	public static final int HEADER_VALUE_MAX_LENGTH = 1024;

	/** Exchange attribute with the identity of the authenticated caller (set by the authentication). */
	public static final String IDENTITY_ATTRIBUTE = "gateway.identity";

	/** Prefix of the Redis counters of a quota. */
	public static final String QUOTA_KEY_PREFIX = "gateway_quota";

	/** Classpath location of the quota script. */
	public static final String QUOTA_SCRIPT_PATH = "scripts/quota.lua";

	/** Message when a daily or monthly quota is used up. */
	public static final String QUOTA_EXCEEDED_MESSAGE = "Quota exceeded: try again when the period starts again";

	/** Header with the requests left today. */
	public static final String QUOTA_DAILY_REMAINING_HEADER = "X-Quota-Daily-Remaining";

	/** Header with the requests left this month. */
	public static final String QUOTA_MONTHLY_REMAINING_HEADER = "X-Quota-Monthly-Remaining";

	/** Prefix of the Redis bucket of an authenticated identity (it cannot clash with an IP address). */
	public static final String IDENTITY_BUCKET_PREFIX = "identity:";

	/** Maximum retries a route can have. */
	public static final int MAX_ROUTE_RETRIES = 5;

	/** Route metadata key with what an endpoint decides for itself (an {@code EndpointPolicyDto}). */
	public static final String ENDPOINT_POLICY_METADATA = "endpoint-policy";

	/** Route metadata key with the methods the route accepts (set only when they are restricted). */
	public static final String ALLOWED_METHODS_METADATA = "allowed-methods";

	/** Message when the method does not match the route. */
	public static final String METHOD_NOT_ALLOWED_MESSAGE = "No route matches the request";

	/** Header that carries the correlation id of a request. */
	public static final String CORRELATION_ID_HEADER = "X-Correlation-Id";

	/** Name of the logger of the access log. */
	public static final String ACCESS_LOGGER_NAME = "gateway.access";

	/** Metric: requests rejected by a policy. */
	public static final String REJECTIONS_METRIC = "gateway.rejections";

	/** Metric: duration of the requests seen by the gateway filter. */
	public static final String REQUESTS_METRIC = "gateway.http.requests";

	/** Placeholder for a value that does not exist (no route, no identity, ...). */
	public static final String NO_VALUE = "-";

	/** Header that carries the API key. */
	public static final String API_KEY_HEADER = "X-API-Key";

	/** Prefix of the Authorization header value that carries a JWT. */
	public static final String BEARER_PREFIX = "Bearer ";

	/** Message returned when no credentials are sent. */
	public static final String AUTHENTICATION_REQUIRED_MESSAGE = "Authentication is required";

	/** Message returned when the API key is not accepted. */
	public static final String API_KEY_INVALID_MESSAGE = "The API key is invalid, expired or not allowed for this route";

	/** Message returned when the JWT cannot be parsed. */
	public static final String JWT_MALFORMED_MESSAGE = "The JWT is malformed";

	/** Message returned when the JWT uses an unexpected algorithm. */
	public static final String JWT_ALGORITHM_NOT_ALLOWED_MESSAGE = "The JWT algorithm is not allowed for this route";

	/** Message returned when the JWT signature does not match. */
	public static final String JWT_SIGNATURE_INVALID_MESSAGE = "The JWT signature is invalid";

	/** Message returned when the JWT has no expiration claim. */
	public static final String JWT_EXPIRATION_MISSING_MESSAGE = "The JWT must contain an expiration time";

	/** Message returned when the JWT is expired. */
	public static final String JWT_EXPIRED_MESSAGE = "The JWT has expired";

	/** Claim of the JWT with the names of the routes it may be used on (optional). */
	public static final String JWT_ROUTES_CLAIM = "routes";

	/** Message returned when the JWT is not meant for the route that is called. */
	public static final String JWT_ROUTE_NOT_ALLOWED_MESSAGE = "The JWT is not valid for this route";

	/** Message returned when the JWT is not valid yet. */
	public static final String JWT_NOT_YET_VALID_MESSAGE = "The JWT is not valid yet";

	/** Message returned when the route security is badly configured. */
	public static final String AUTH_CONFIG_ERROR_MESSAGE = "Authentication is not properly configured for this route";

	/** Message returned when the credentials cannot be validated. */
	public static final String AUTH_VALIDATION_ERROR_MESSAGE = "Unable to validate the credentials";

	/** Order of the gateway filter: it must run before any other filter. */
	public static final int IP_FILTER_ORDER = Ordered.HIGHEST_PRECEDENCE;

	/** Order of the global exception handler: it must run before the default Spring one (-1). */
	public static final int EXCEPTION_HANDLER_ORDER = -2;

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

	/**
	 * Instantiates a new constants class. Not intended to be instantiated.
	 */
	private Constants() {
		throw new UnsupportedOperationException("Utility class");
	}

}
