package com.juniverse.security.gateway.util;

/**
 * Application-wide constants shared across several classes.
 *
 * @author Java Universe
 */
public final class Constants {

	/** Base path of the security API. */
	public static final String API_BASE_PATH = "/api/security";

	/** Path of the OAuth2 client management (administrator). */
	public static final String CLIENTS_PATH = API_BASE_PATH + "/clients";

	/** Path of the API keys of a client (OAuth2 access token). */
	public static final String API_KEYS_PATH = API_BASE_PATH + "/api-keys";

	/** Path of the public signing key. */
	public static final String PUBLIC_KEY_PATH = API_BASE_PATH + "/public-key";

	/** Name of the HTTP Basic security scheme in the OpenAPI document. */
	public static final String BASIC_AUTH_SCHEME = "basicAuth";

	/** Name of the Bearer security scheme in the OpenAPI document. */
	public static final String BEARER_AUTH_SCHEME = "bearerAuth";

	/** Message format: too many failed attempts, with the minutes left. */
	public static final String LOCKED_MESSAGE_FORMAT =
			"Too many failed attempts. Try again in %d minute(s)";

	/** Role of the administrators of the console. */
	public static final String ADMIN_ROLE = "ADMIN";

	/** Role of the other users of the console. */
	public static final String USER_ROLE = "USER";

	/** Role of an OAuth2 client authenticated with its access token. */
	public static final String CLIENT_ROLE = "CLIENT";

	/** Claim of the access token with the names of the routes the client may use. */
	public static final String ROUTES_CLAIM = "routes";

	/** Algorithm of the signing key. */
	public static final String SIGNING_ALGORITHM = "RS256";

	/** Size of the RSA signing key, in bits. */
	public static final int RSA_KEY_BITS = 2048;

	/** Identifier of the first signing key. */
	public static final String FIRST_KEY_ID = "sbj-gateway-security-1";

	/** Default page number (as text, for annotations). */
	public static final String DEFAULT_PAGE = "0";

	/** Default page size (as text, for annotations). */
	public static final String DEFAULT_PAGE_SIZE = "20";

	/** Maximum page size. */
	public static final int MAX_PAGE_SIZE = 100;

	/** Prefix of the generated API keys (the gateway only hashes them, the prefix is for humans). */
	public static final String API_KEY_PREFIX = "sbj_";

	/** Number of random bytes of a generated API key. */
	public static final int API_KEY_RANDOM_BYTES = 32;

	/** Number of random bytes of a generated client secret. */
	public static final int CLIENT_SECRET_RANDOM_BYTES = 32;

	/** Default lifetime of an access token, in seconds. */
	public static final int DEFAULT_TOKEN_TTL_SECONDS = 3600;

	/** Minimum lifetime of an access token, in seconds. */
	public static final int MIN_TOKEN_TTL_SECONDS = 60;

	/** Maximum lifetime of an access token, in seconds. */
	public static final int MAX_TOKEN_TTL_SECONDS = 86400;

	/** Entity label: client. */
	public static final String CLIENT_LABEL = "Client";

	/** Entity label: API key. */
	public static final String API_KEY_LABEL = "API key";

	/** Message format: resource not found by numeric id. */
	public static final String NOT_FOUND_FORMAT = "%s not found with id %d";

	/** Message format: resource not found by name. */
	public static final String NOT_FOUND_NAME_FORMAT = "%s not found: %s";

	/** Message format: some routes do not exist. */
	public static final String ROUTES_DO_NOT_EXIST_FORMAT = "These routes do not exist: %s";

	/** Message format: the client id is already used. */
	public static final String CLIENT_EXISTS_FORMAT = "A client with the id '%s' already exists";

	/** Message format: the client may not use the route. */
	public static final String ROUTE_NOT_ALLOWED_FORMAT = "The client is not allowed to use the route '%s'";

	/** Message format: the client reached its API keys limit. */
	public static final String API_KEY_LIMIT_FORMAT = "The client already has the maximum of %d API keys";

	/** Message: the client of the token is not active any more. */
	public static final String CLIENT_NOT_ACTIVE_MESSAGE = "The client is not active";

	/** Message: the client has no routes, so it cannot receive tokens. */
	public static final String CLIENT_WITHOUT_ROUTES_MESSAGE = "The client has no routes";

	/** Message: the request body cannot be read. */
	public static final String MALFORMED_BODY_MESSAGE = "The request body is missing or malformed";

	/** Message: the request is not valid. */
	public static final String VALIDATION_FAILED_MESSAGE = "The request is not valid";

	/** Message: a database constraint was violated. */
	public static final String DATA_INTEGRITY_MESSAGE = "The operation violates a data integrity constraint";

	/** Message: the credentials are missing or wrong. */
	public static final String UNAUTHORIZED_MESSAGE = "Authentication is required";

	/** Message: the user is not allowed to do it. */
	public static final String FORBIDDEN_MESSAGE = "Access denied";

	/** Message: unexpected error. */
	public static final String INTERNAL_ERROR_MESSAGE = "Unexpected internal error";

	/**
	 * Instantiates a new constants class. Not intended to be instantiated.
	 */
	private Constants() {
		throw new UnsupportedOperationException("Utility class");
	}

}
