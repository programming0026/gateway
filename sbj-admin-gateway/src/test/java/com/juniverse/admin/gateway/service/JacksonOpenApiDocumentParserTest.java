package com.juniverse.admin.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.juniverse.admin.gateway.dto.ParsedApiDto;
import com.juniverse.admin.gateway.dto.ParsedOperationDto;
import com.juniverse.admin.gateway.enums.RouteMethod;
import com.juniverse.admin.gateway.enums.SecurityKind;
import com.juniverse.admin.gateway.exception.ServicioException;

/**
 * Tests for {@link JacksonOpenApiDocumentParser}.
 */
public class JacksonOpenApiDocumentParserTest {

	private final JacksonOpenApiDocumentParser parser = new JacksonOpenApiDocumentParser();

	private static final String YAML_V3 = """
			openapi: 3.0.3
			info:
			  title: Orders API
			  version: 1.2.0
			servers:
			  - url: https://{env}.example.com/v1
			    variables:
			      env:
			        default: api
			security:
			  - key: []
			paths:
			  /orders:
			    parameters:
			      - name: X-Tenant
			        in: header
			        required: true
			    get:
			      operationId: listOrders
			      parameters:
			        - name: X-Trace
			          in: header
			          required: false
			        - name: Authorization
			          in: header
			          required: true
			    post:
			      operationId: createOrder
			      security: []
			  /orders/{id}:
			    delete:
			      parameters:
			        - $ref: '#/components/parameters/Region'
			      security:
			        - jwt: []
			    x-internal: true
			components:
			  parameters:
			    Region:
			      name: X-Region
			      in: header
			      required: true
			  securitySchemes:
			    key:
			      type: apiKey
			      in: header
			      name: X-API-Key
			    jwt:
			      type: http
			      scheme: bearer
			""";

	private static ParsedOperationDto find(ParsedApiDto api, RouteMethod method, String path) {
		return api.operations().stream().filter(op -> op.method() == method && op.path().equals(path)).findFirst().orElseThrow();
	}

	@Test
	public void readsAnOpenApi3YamlDocument() {
		ParsedApiDto api = parser.parse(YAML_V3);

		assertEquals("Orders API", api.title());
		assertEquals("1.2.0", api.version());
		assertEquals("https://api.example.com/v1", api.serverUrl());
		assertEquals(3, api.operations().size());
		ParsedOperationDto list = find(api, RouteMethod.GET, "/orders");
		assertEquals("listOrders", list.operationId());
		// path level + operation level, only the required ones, never the ones the gateway handles
		assertEquals(List.of("X-Tenant"), list.requiredHeaders());
		assertEquals(Set.of(SecurityKind.API_KEY), list.security().kinds());
	}

	@Test
	public void anOperationWithEmptySecurityIsPublicAndOneWithItsOwnSecurityOverridesTheGlobalOne() {
		ParsedApiDto api = parser.parse(YAML_V3);

		assertTrue(find(api, RouteMethod.POST, "/orders").security().kinds().isEmpty());
		assertEquals(Set.of(SecurityKind.JWT), find(api, RouteMethod.DELETE, "/orders/{id}").security().kinds());
	}

	@Test
	public void followsTheReferencesOfParameters() {
		ParsedApiDto api = parser.parse(YAML_V3);

		assertEquals(List.of("X-Region"), find(api, RouteMethod.DELETE, "/orders/{id}").requiredHeaders());
	}

	@Test
	public void readsJsonIndentedWithTabs() {
		String json = "{\n\t\"openapi\": \"3.1.0\",\n\t\"info\": {\"title\": \"T\"},\n\t\"paths\": {\"/a\": {\"get\": {}}}\n}";

		ParsedApiDto api = parser.parse(json);

		assertEquals(1, api.operations().size());
		assertEquals(null, api.serverUrl());
	}

	@Test
	public void readsASwagger2Document() {
		String swagger = """
				swagger: '2.0'
				info: {title: Pets, version: '1'}
				host: pets.example.com
				basePath: /api
				schemes: [http, https]
				securityDefinitions:
				  k: {type: apiKey, in: header, name: X-Pets-Key}
				  b: {type: basic}
				paths:
				  /pets:
				    get:
				      security: [{k: []}]
				    put:
				      security: [{b: []}]
				""";

		ParsedApiDto api = parser.parse(swagger);

		assertEquals("https://pets.example.com/api", api.serverUrl());
		assertEquals(Set.of(SecurityKind.API_KEY), find(api, RouteMethod.GET, "/pets").security().kinds());
		assertEquals(Set.of(SecurityKind.UNSUPPORTED), find(api, RouteMethod.PUT, "/pets").security().kinds());
		// the key goes in another header than the one the gateway reads
		assertTrue(api.warnings().stream().anyMatch(w -> w.contains("X-Pets-Key") && w.contains("X-API-Key")));
		assertTrue(api.warnings().stream().anyMatch(w -> w.contains("not supported")));
	}

	@Test
	public void aKeyOutsideTheHeadersIsUnsupportedAndOAuthIsJwt() {
		String doc = """
				openapi: 3.0.0
				info: {title: T}
				paths:
				  /a:
				    get: {security: [{q: []}]}
				    post: {security: [{o: []}]}
				components:
				  securitySchemes:
				    q: {type: apiKey, in: query, name: key}
				    o: {type: oauth2, flows: {}}
				""";

		ParsedApiDto api = parser.parse(doc);

		assertEquals(Set.of(SecurityKind.UNSUPPORTED), find(api, RouteMethod.GET, "/a").security().kinds());
		assertEquals(Set.of(SecurityKind.JWT), find(api, RouteMethod.POST, "/a").security().kinds());
	}

	@Test
	public void ignoresInvalidHeaderNamesWithAWarning() {
		String doc = """
				openapi: 3.0.0
				info: {title: T}
				paths:
				  /a:
				    get:
				      parameters:
				        - {name: 'Bad Header', in: header, required: true}
				""";

		ParsedApiDto api = parser.parse(doc);

		assertTrue(api.operations().get(0).requiredHeaders().isEmpty());
		assertTrue(api.warnings().stream().anyMatch(w -> w.contains("Bad Header")));
	}

	@Test
	public void rejectsTextThatIsNotAnOpenApiDocument() {
		for (String text : new String[] { "", "hello", "[1, 2]", "{\"name\": \"x\"}", "openapi: [", "swagger: '1.2'\npaths: {}" }) {
			assertThrows(ServicioException.class, () -> parser.parse(text), text);
		}
	}
}
