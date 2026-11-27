package com.juniverse.admin.gateway.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.juniverse.admin.gateway.dto.ParsedApiDto;
import com.juniverse.admin.gateway.dto.ParsedOperationDto;
import com.juniverse.admin.gateway.dto.SecurityRequirementDto;
import com.juniverse.admin.gateway.enums.RouteMethod;
import com.juniverse.admin.gateway.enums.SecurityKind;
import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.util.Constants;

import tools.jackson.dataformat.yaml.YAMLMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Default {@link OpenApiDocumentParser}. It reads the document into plain maps and lists (never into
 * objects of the document's choosing), understands OpenAPI 3.x and Swagger 2.0, and follows the
 * {@code $ref} of parameters. Only what the import uses is read.
 *
 * @author Java Universe
 */
@Component
public class JacksonOpenApiDocumentParser implements OpenApiDocumentParser {

	/** Methods of a path item that are operations. */
	private static final Set<String> HTTP_METHODS = Set.of("get", "put", "post", "delete", "options", "head", "patch");

	/** Headers the gateway handles itself: they are never required headers. */
	private static final Set<String> HANDLED_HEADERS = Set.of("authorization", "content-type", "accept", "x-api-key");

	/** Names the gateway accepts for a required header. */
	private static final Pattern HEADER_NAME = Pattern.compile("^[A-Za-z0-9-]{1,100}$");

	/** Deepest {@code $ref} chain that is followed. */
	private static final int MAX_REF_DEPTH = 5;

	/** Reads JSON. */
	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	/** Reads YAML. */
	private final YAMLMapper yamlMapper = YAMLMapper.builder().build();

	/**
	 * Parses a document.
	 *
	 * @param text the document
	 * @return what the import needs
	 */
	@Override
	public ParsedApiDto parse(String text) {
		Map<String, Object> doc = read(text);
		boolean v3 = doc.get("openapi") instanceof String version && version.startsWith("3.");
		boolean v2 = "2.0".equals(String.valueOf(doc.get("swagger")));
		if (!v3 && !v2) {
			throw ServicioException.badRequest(Constants.OPENAPI_NOT_VALID_MESSAGE);
		}
		Set<String> warnings = new LinkedHashSet<>();
		Set<String> schemeHeaders = new LinkedHashSet<>();
		Map<String, SecurityKind> schemes = readSchemes(doc, v3 ? "components.securitySchemes" : "securityDefinitions",
				warnings, schemeHeaders);
		List<Object> globalSecurity = list(doc.get("security"));
		Map<String, Object> info = map(doc.get("info"));
		List<ParsedOperationDto> operations = new ArrayList<>();
		for (Map.Entry<String, Object> pathEntry : map(doc.get("paths")).entrySet()) {
			if (!pathEntry.getKey().startsWith("/")) {
				continue;
			}
			Map<String, Object> pathItem = map(pathEntry.getValue());
			for (Map.Entry<String, Object> methodEntry : pathItem.entrySet()) {
				String method = methodEntry.getKey().toLowerCase(Locale.ROOT);
				if (!HTTP_METHODS.contains(method)) {
					continue;
				}
				Map<String, Object> operation = map(methodEntry.getValue());
				List<Object> security = operation.containsKey("security") ? list(operation.get("security"))
						: globalSecurity;
				operations.add(new ParsedOperationDto(RouteMethod.valueOf(method.toUpperCase(Locale.ROOT)),
						pathEntry.getKey(), stringOrNull(operation.get("operationId")),
						requiredHeaders(doc, pathItem, operation, schemeHeaders, warnings),
						new SecurityRequirementDto(kindsOf(security, schemes))));
			}
		}
		return new ParsedApiDto(string(info.get("title"), "api"), stringOrNull(info.get("version")),
				v3 ? serverOfV3(doc) : serverOfV2(doc), operations, new ArrayList<>(warnings));
	}

	private Map<String, Object> read(String text) {
		try {
			String trimmed = text.trim();
			// JSON may be indented with tabs, which YAML does not allow
			Object value = trimmed.startsWith("{") ? jsonMapper.readValue(trimmed, Object.class)
					: yamlMapper.readValue(trimmed, Object.class);
			if (value instanceof Map<?, ?>) {
				return map(value);
			}
		} catch (RuntimeException e) {
			// falls to the message below: the details of the parser are not shown
		}
		throw ServicioException.badRequest(Constants.OPENAPI_NOT_VALID_MESSAGE);
	}

	private Map<String, SecurityKind> readSchemes(Map<String, Object> doc, String where, Set<String> warnings,
			Set<String> schemeHeaders) {
		Object node = doc;
		for (String part : where.split("\\.")) {
			node = map(node).get(part);
		}
		Map<String, SecurityKind> result = new HashMap<>();
		for (Map.Entry<String, Object> entry : map(node).entrySet()) {
			Map<String, Object> scheme = map(entry.getValue());
			String type = string(scheme.get("type"), "").toLowerCase(Locale.ROOT);
			SecurityKind kind = switch (type) {
			case "apikey" -> apiKeyKind(entry.getKey(), scheme, warnings, schemeHeaders);
			case "http" -> "bearer".equalsIgnoreCase(string(scheme.get("scheme"), "")) ? SecurityKind.JWT
					: SecurityKind.UNSUPPORTED;
			case "oauth2", "openidconnect" -> SecurityKind.JWT;
			default -> SecurityKind.UNSUPPORTED;
			};
			if (kind == SecurityKind.UNSUPPORTED && !"apikey".equals(type)) {
				warnings.add("The security scheme '" + entry.getKey() + "' (" + type + ") is not supported by the gateway");
			}
			result.put(entry.getKey(), kind);
		}
		return result;
	}

	private SecurityKind apiKeyKind(String name, Map<String, Object> scheme, Set<String> warnings,
			Set<String> schemeHeaders) {
		if (!"header".equalsIgnoreCase(string(scheme.get("in"), ""))) {
			warnings.add("The security scheme '" + name + "' sends the API key outside a header: the gateway only "
					+ "reads it from the X-API-Key header");
			return SecurityKind.UNSUPPORTED;
		}
		String header = string(scheme.get("name"), "");
		schemeHeaders.add(header.toLowerCase(Locale.ROOT));
		if (!"x-api-key".equalsIgnoreCase(header)) {
			warnings.add("The security scheme '" + name + "' sends the API key in the header '" + header
					+ "': the gateway reads it from X-API-Key, so the clients must use that header");
		}
		return SecurityKind.API_KEY;
	}

	private Set<SecurityKind> kindsOf(List<Object> requirements, Map<String, SecurityKind> schemes) {
		Set<SecurityKind> kinds = new LinkedHashSet<>();
		for (Object requirement : requirements) {
			for (String schemeName : map(requirement).keySet()) {
				kinds.add(schemes.getOrDefault(schemeName, SecurityKind.UNSUPPORTED));
			}
		}
		return kinds;
	}

	private List<String> requiredHeaders(Map<String, Object> doc, Map<String, Object> pathItem,
			Map<String, Object> operation, Set<String> schemeHeaders, Set<String> warnings) {
		Map<String, String> found = new java.util.LinkedHashMap<>();
		List<Object> parameters = new ArrayList<>(list(pathItem.get("parameters")));
		parameters.addAll(list(operation.get("parameters")));
		for (Object raw : parameters) {
			Map<String, Object> parameter = resolve(doc, map(raw));
			String name = string(parameter.get("name"), "");
			String lower = name.toLowerCase(Locale.ROOT);
			if (!"header".equals(string(parameter.get("in"), "")) || !Boolean.TRUE.equals(parameter.get("required"))
					|| HANDLED_HEADERS.contains(lower) || schemeHeaders.contains(lower)) {
				continue;
			}
			if (!HEADER_NAME.matcher(name).matches()) {
				warnings.add("The required header '" + name + "' is not a valid header name and was ignored");
				continue;
			}
			found.putIfAbsent(lower, name);
		}
		return new ArrayList<>(found.values());
	}

	private Map<String, Object> resolve(Map<String, Object> doc, Map<String, Object> node) {
		Map<String, Object> current = node;
		for (int depth = 0; depth < MAX_REF_DEPTH && current.get("$ref") instanceof String ref
				&& ref.startsWith("#/"); depth++) {
			Object target = doc;
			for (String part : ref.substring(2).split("/")) {
				target = map(target).get(part.replace("~1", "/").replace("~0", "~"));
			}
			current = map(target);
		}
		return current;
	}

	private String serverOfV3(Map<String, Object> doc) {
		List<Object> servers = list(doc.get("servers"));
		if (servers.isEmpty()) {
			return null;
		}
		Map<String, Object> server = map(servers.get(0));
		String url = stringOrNull(server.get("url"));
		if (url == null) {
			return null;
		}
		for (Map.Entry<String, Object> variable : map(server.get("variables")).entrySet()) {
			url = url.replace("{" + variable.getKey() + "}", string(map(variable.getValue()).get("default"), ""));
		}
		return url;
	}

	private String serverOfV2(Map<String, Object> doc) {
		String basePath = string(doc.get("basePath"), "");
		String host = stringOrNull(doc.get("host"));
		if (host == null) {
			return basePath.isEmpty() ? null : basePath;
		}
		List<Object> schemes = list(doc.get("schemes"));
		String scheme = schemes.contains("https") ? "https" : schemes.isEmpty() ? "https" : String.valueOf(schemes.get(0));
		return scheme + "://" + host + basePath;
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> map(Object value) {
		return value instanceof Map<?, ?> ? (Map<String, Object>) value : Map.of();
	}

	@SuppressWarnings("unchecked")
	private static List<Object> list(Object value) {
		return value instanceof List<?> ? (List<Object>) value : List.of();
	}

	private static String string(Object value, String fallback) {
		return value == null ? fallback : String.valueOf(value);
	}

	private static String stringOrNull(Object value) {
		return value == null || String.valueOf(value).isBlank() ? null : String.valueOf(value);
	}
}
