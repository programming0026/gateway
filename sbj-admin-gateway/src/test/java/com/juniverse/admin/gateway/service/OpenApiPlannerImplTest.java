package com.juniverse.admin.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.juniverse.admin.gateway.dto.OpenApiImportRequestDto;
import com.juniverse.admin.gateway.dto.OpenApiPlanDto;
import com.juniverse.admin.gateway.dto.OpenApiRouteItemDto;
import com.juniverse.admin.gateway.dto.ParsedApiDto;
import com.juniverse.admin.gateway.dto.ParsedOperationDto;
import com.juniverse.admin.gateway.dto.SecurityRequirementDto;
import com.juniverse.admin.gateway.enums.AuthMode;
import com.juniverse.admin.gateway.enums.OpenApiImportMode;
import com.juniverse.admin.gateway.enums.OpenApiItemStatus;
import com.juniverse.admin.gateway.enums.RouteMethod;
import com.juniverse.admin.gateway.enums.SecurityKind;
import com.juniverse.admin.gateway.exception.ServicioException;

/**
 * Tests for {@link OpenApiPlannerImpl}.
 */
public class OpenApiPlannerImplTest {

	private final OpenApiPlannerImpl planner = new OpenApiPlannerImpl();

	private static ParsedOperationDto op(RouteMethod method, String path, String id, List<String> headers,
			SecurityKind... kinds) {
		return new ParsedOperationDto(method, path, id, headers, new SecurityRequirementDto(Set.of(kinds)));
	}

	private static ParsedApiDto api(String server, ParsedOperationDto... operations) {
		return new ParsedApiDto("Orders API", "1", server, List.of(operations), List.of("a warning"));
	}

	private static OpenApiImportRequestDto request(OpenApiImportMode mode, String prefix, String target) {
		return new OpenApiImportRequestDto(null, "x", prefix, mode, null, target, null, null);
	}

	private OpenApiPlanDto plan(ParsedApiDto api, OpenApiImportRequestDto request) {
		return planner.plan(api, request, Set.of(), Map.of());
	}

	@Test
	public void perApiCreatesOneRouteWithThePrefixStrippedAndTheBasePathKept() {
		OpenApiPlanDto plan = plan(api("https://api.example.com/v1", op(RouteMethod.GET, "/orders", "list", List.of())),
				request(OpenApiImportMode.PER_API, "orders/", null));

		OpenApiRouteItemDto item = plan.items().get(0);
		assertEquals(1, plan.items().size());
		assertEquals("orders-api", item.name());
		// public /orders/v1/... -> stripped /orders -> the service receives /v1/...
		assertEquals("/orders/v1/**", item.path());
		assertEquals("https://api.example.com", item.uri());
		assertEquals(1, item.stripPrefix());
		assertEquals(List.of(), item.methods());
		assertEquals(OpenApiItemStatus.NEW, item.status());
		assertEquals(List.of("a warning"), plan.warnings());
		assertEquals(1, plan.newCount());
	}

	@Test
	public void aPrefixOfSeveralSegmentsStripsAllOfThem() {
		OpenApiRouteItemDto item = plan(api("http://orders:8080", op(RouteMethod.GET, "/a", null, List.of())),
				request(OpenApiImportMode.PER_API, "/team/orders", null)).items().get(0);

		assertEquals("/team/orders/**", item.path());
		assertEquals(2, item.stripPrefix());
	}

	@Test
	public void perOperationCreatesOneRoutePerMethodAndPath() {
		OpenApiPlanDto plan = plan(api("http://orders:8080", op(RouteMethod.GET, "/orders/{id}", "getOrder", List.of()),
				op(RouteMethod.DELETE, "/orders/{id}", null, List.of())), request(OpenApiImportMode.PER_OPERATION, "/o", null));

		assertEquals(2, plan.items().size());
		assertEquals("orders-api-getorder", plan.items().get(0).name());
		assertEquals("/o/orders/{id}", plan.items().get(0).path());
		assertEquals(List.of(RouteMethod.GET), plan.items().get(0).methods());
		assertEquals("orders-api-delete-orders-id", plan.items().get(1).name());
		assertEquals(List.of(RouteMethod.DELETE), plan.items().get(1).methods());
	}

	@Test
	public void routeNamesAreUniqueEvenWhenTwoOperationsGetTheSameSlug() {
		OpenApiPlanDto plan = plan(api("http://x:1", op(RouteMethod.GET, "/a", "same", List.of()),
				op(RouteMethod.POST, "/b", "same", List.of())), request(OpenApiImportMode.PER_OPERATION, "/p", null));

		assertEquals("orders-api-same", plan.items().get(0).name());
		assertEquals("orders-api-same-2", plan.items().get(1).name());
	}

	@Test
	public void theTargetCanBeGivenWhenTheDocumentHasNoAbsoluteServer() {
		OpenApiRouteItemDto item = plan(api("/relative", op(RouteMethod.GET, "/a", null, List.of())),
				request(OpenApiImportMode.PER_API, "/o", "https://svc.internal:9000/ignored/")).items().get(0);

		assertEquals("https://svc.internal:9000", item.uri());
		assertEquals("/o/ignored/**", item.path());

		assertThrows(ServicioException.class, () -> plan(api("/relative", op(RouteMethod.GET, "/a", null, List.of())),
				request(OpenApiImportMode.PER_API, "/o", null)));
		assertThrows(ServicioException.class, () -> plan(api(null, op(RouteMethod.GET, "/a", null, List.of())),
				request(OpenApiImportMode.PER_API, "/o", "ftp://x")));
	}

	@Test
	public void withoutPrefixNorBasePathTheRouteWouldMatchEverythingAndIsRejected() {
		assertThrows(ServicioException.class, () -> plan(api("http://x:1", op(RouteMethod.GET, "/a", null, List.of())),
				request(OpenApiImportMode.PER_API, "", null)));
		// a base path in the server is enough
		assertEquals("/v2/**", plan(api("http://x:1/v2", op(RouteMethod.GET, "/a", null, List.of())),
				request(OpenApiImportMode.PER_API, null, null)).items().get(0).path());
	}

	@Test
	public void rejectsAPrefixWithUnsafeCharacters() {
		assertThrows(ServicioException.class, () -> plan(api("http://x:1", op(RouteMethod.GET, "/a", null, List.of())),
				request(OpenApiImportMode.PER_API, "/a b", null)));
		assertThrows(ServicioException.class, () -> plan(api("http://x:1", op(RouteMethod.GET, "/a", null, List.of())),
				request(OpenApiImportMode.PER_API, "/a/**", null)));
	}

	@Test
	public void anApiKeyBecomesTheApiKeyMode() {
		OpenApiRouteItemDto item = plan(api("http://x:1", op(RouteMethod.GET, "/a", null, List.of(), SecurityKind.API_KEY)),
				request(OpenApiImportMode.PER_API, "/o", null)).items().get(0);

		assertEquals(AuthMode.API_KEY, item.authMode());
		assertTrue(item.enabled());
	}

	@Test
	public void aRouteThatNeedsJwtOrUnsupportedSecurityIsCreatedDisabled() {
		OpenApiPlanDto jwt = plan(api("http://x:1", op(RouteMethod.GET, "/a", null, List.of(), SecurityKind.JWT)),
				request(OpenApiImportMode.PER_API, "/o", null));
		OpenApiPlanDto mixed = plan(api("http://x:1", op(RouteMethod.GET, "/a", null, List.of(), SecurityKind.API_KEY, SecurityKind.UNSUPPORTED)),
				request(OpenApiImportMode.PER_API, "/o", null));

		for (OpenApiRouteItemDto item : List.of(jwt.items().get(0), mixed.items().get(0))) {
			assertFalse(item.enabled());
			assertNull(item.authMode());
			assertFalse(item.notes().isEmpty());
		}
	}

	@Test
	public void perOperationOnlySecuresTheOperationsThatAskForIt() {
		OpenApiPlanDto plan = plan(api("http://x:1", op(RouteMethod.GET, "/a", "pub", List.of()),
				op(RouteMethod.POST, "/a", "priv", List.of(), SecurityKind.API_KEY)), request(OpenApiImportMode.PER_OPERATION, "/o", null));

		assertNull(plan.items().get(0).authMode());
		assertEquals(AuthMode.API_KEY, plan.items().get(1).authMode());
	}

	@Test
	public void perApiWithSomePublicOperationsSecuresTheWholeRouteAndSaysSo() {
		OpenApiRouteItemDto item = plan(api("http://x:1", op(RouteMethod.GET, "/a", null, List.of()),
				op(RouteMethod.POST, "/a", null, List.of(), SecurityKind.API_KEY)), request(OpenApiImportMode.PER_API, "/o", null))
				.items().get(0);

		assertEquals(AuthMode.API_KEY, item.authMode());
		assertTrue(item.notes().get(0).contains("public"));
	}

	@Test
	public void theSecurityCanBeLeftOut() {
		OpenApiImportRequestDto request = new OpenApiImportRequestDto(null, "x", "/o", OpenApiImportMode.PER_API, null,
				null, false, false);
		OpenApiRouteItemDto item = plan(api("http://x:1", op(RouteMethod.GET, "/a", null, List.of("X-Tenant"), SecurityKind.API_KEY)),
				request).items().get(0);

		assertNull(item.authMode());
		assertTrue(item.enabled());
		assertTrue(item.requiredHeaders().isEmpty());
		assertTrue(item.notes().get(0).contains("open"));
	}

	@Test
	public void perApiOnlyRequiresTheHeadersEveryOperationRequires() {
		OpenApiRouteItemDto item = plan(api("http://x:1", op(RouteMethod.GET, "/a", null, List.of("X-Tenant", "X-Only-A")),
				op(RouteMethod.POST, "/b", null, List.of("x-tenant"))), request(OpenApiImportMode.PER_API, "/o", null)).items().get(0);

		assertEquals(List.of("X-Tenant"), item.requiredHeaders());
	}

	@Test
	public void routesThatExistAreMarkedAndSkipped() {
		OpenApiPlanDto plan = planner.plan(
				api("http://x:1", op(RouteMethod.GET, "/a", "one", List.of()), op(RouteMethod.POST, "/a", "two", List.of())),
				request(OpenApiImportMode.PER_OPERATION, "/o", null), Set.of("orders-api-one", "mine"),
				Map.of(OpenApiPlannerImpl.routeKey("/o/a", List.of(RouteMethod.POST)), "mine"));

		// the name is taken by another route: the new one gets a number
		assertEquals("orders-api-one-2", plan.items().get(0).name());
		assertEquals(OpenApiItemStatus.NEW, plan.items().get(0).status());
		// the same path and method exists: skipped, and it shows the name of the route that exists
		assertEquals("mine", plan.items().get(1).name());
		assertEquals(OpenApiItemStatus.EXISTING, plan.items().get(1).status());
		assertEquals(1, plan.newCount());
		assertEquals(1, plan.skippedCount());
	}

	@Test
	public void aNameThatExistsGetsASuffixInPerApiMode() {
		OpenApiRouteItemDto item = planner.plan(api("http://x:1", op(RouteMethod.GET, "/a", null, List.of())),
				request(OpenApiImportMode.PER_API, "/o", null), Set.of("orders-api"), Map.of()).items().get(0);

		assertEquals("orders-api-2", item.name());
		assertEquals(OpenApiItemStatus.NEW, item.status());
	}

	@Test
	public void rejectsADocumentWithoutOperationsAndAnImportOfTooManyRoutes() {
		assertThrows(ServicioException.class, () -> plan(api("http://x:1"), request(OpenApiImportMode.PER_API, "/o", null)));

		List<ParsedOperationDto> many = new ArrayList<>();
		for (int i = 0; i < 201; i++) {
			many.add(op(RouteMethod.GET, "/p" + i, null, List.of()));
		}
		ParsedApiDto big = new ParsedApiDto("T", null, "http://x:1", many, List.of());
		assertThrows(ServicioException.class, () -> plan(big, request(OpenApiImportMode.PER_OPERATION, "/o", null)));
		assertEquals(1, plan(big, request(OpenApiImportMode.PER_API, "/o", null)).items().size());
	}

	@Test
	public void theSlugOfANameIsSafe() {
		assertEquals("orders-api", OpenApiPlannerImpl.slug("  Orders API! "));
		assertEquals("api", OpenApiPlannerImpl.slug("???"));
	}

	@Test
	public void warnsWhenAnExistingWildcardRouteAlsoMatchesTheNewPath() {
		ParsedApiDto api = api("http://x:1", op(RouteMethod.GET, "/list", null, List.of()));
		Map<String, String> existing = Map.of(OpenApiPlannerImpl.routeKey("/orders/**", List.of()), "orders-microservices");

		OpenApiRouteItemDto overlapping = planner.plan(api, request(OpenApiImportMode.PER_OPERATION, "/orders", null), Set.of(),
				existing).items().get(0);
		OpenApiRouteItemDto other = planner.plan(api, request(OpenApiImportMode.PER_OPERATION, "/shop", null), Set.of(),
				existing).items().get(0);

		assertTrue(overlapping.notes().stream().anyMatch(note -> note.contains("orders-microservices")));
		assertEquals(OpenApiItemStatus.NEW, overlapping.status());
		assertTrue(other.notes().isEmpty());
	}

	@Test
	public void noOverlapWhenTheExistingRouteOnlyAcceptsOtherMethods() {
		ParsedApiDto api = api("http://x:1", op(RouteMethod.GET, "/list", null, List.of()));
		Map<String, String> existing = Map.of(OpenApiPlannerImpl.routeKey("/orders/**", List.of(RouteMethod.POST)), "writes");

		OpenApiRouteItemDto item = planner.plan(api, request(OpenApiImportMode.PER_OPERATION, "/orders", null), Set.of(),
				existing).items().get(0);

		assertTrue(item.notes().isEmpty());
	}

	@Test
	public void warnsWhenOneOfSeveralPatternsOfAnExistingRouteMatches() {
		ParsedApiDto api = api("http://x:1", op(RouteMethod.GET, "/list", null, List.of()));
		Map<String, String> existing = Map.of(
				OpenApiPlannerImpl.routeKey("/placeholder/posts/**,/placeholder/comments/**", List.of(RouteMethod.GET)), "placeholder");

		assertTrue(planner.plan(api, request(OpenApiImportMode.PER_OPERATION, "/placeholder/comments", null), Set.of(), existing)
				.items().get(0).notes().stream().anyMatch(note -> note.contains("placeholder")));
		assertTrue(planner.plan(api, request(OpenApiImportMode.PER_OPERATION, "/placeholder/todos", null), Set.of(), existing)
				.items().get(0).notes().isEmpty());
	}

	private static OpenApiImportRequestDto endpointsRequest(String prefix, String target) {
		return new OpenApiImportRequestDto(null, "x", prefix, OpenApiImportMode.ENDPOINTS, null, target, null, null);
	}

	@Test
	public void endpointsModeCreatesOneRouteWhoseEndpointsAreTheOperations() {
		OpenApiPlanDto plan = plan(api("https://api.example.com/v1", op(RouteMethod.GET, "/orders", "list", List.of()),
				op(RouteMethod.POST, "/orders", "create", List.of()), op(RouteMethod.GET, "/orders/{id}", "get", List.of())),
				endpointsRequest("/shop", null));

		assertEquals(1, plan.items().size());
		OpenApiRouteItemDto item = plan.items().get(0);
		assertEquals("orders-api", item.name());
		assertEquals("/shop", item.prefix());
		assertEquals(1, item.stripPrefix());
		assertEquals("https://api.example.com", item.uri());
		assertEquals(List.of(), item.methods());
		// the prefix is removed, so the service receives the base path of its server and the path of the operation
		assertEquals("/shop/v1/orders,/shop/v1/orders/{id}", item.path());
		assertEquals(2, item.endpoints().size());
		assertEquals("/v1/orders", item.endpoints().get(0).path());
		assertEquals(List.of(RouteMethod.GET, RouteMethod.POST), item.endpoints().get(0).methods());
		assertEquals("/v1/orders/{id}", item.endpoints().get(1).path());
		assertEquals(List.of(RouteMethod.GET), item.endpoints().get(1).methods());
		assertTrue(item.endpoints().stream().allMatch(endpoint -> endpoint.enabled()));
		assertEquals(OpenApiItemStatus.NEW, item.status());
	}

	@Test
	public void anOperationThatNeedsJwtGetsItsOwnDisabledEndpointAndTheRestIsStillSecured() {
		OpenApiPlanDto plan = plan(api("http://x:1", op(RouteMethod.GET, "/a", "get", List.of(), SecurityKind.API_KEY),
				op(RouteMethod.DELETE, "/a", "del", List.of(), SecurityKind.JWT),
				op(RouteMethod.POST, "/b", "post", List.of(), SecurityKind.API_KEY)), endpointsRequest("/o", null));

		OpenApiRouteItemDto item = plan.items().get(0);
		assertEquals(AuthMode.API_KEY, item.authMode());
		assertTrue(item.enabled());
		assertEquals(3, item.endpoints().size());
		assertEquals(List.of(RouteMethod.GET), item.endpoints().get(0).methods());
		assertEquals(true, item.endpoints().get(0).enabled());
		// the same path, other methods: a separate endpoint that is created disabled
		assertEquals("/a", item.endpoints().get(1).path());
		assertEquals(List.of(RouteMethod.DELETE), item.endpoints().get(1).methods());
		assertEquals(false, item.endpoints().get(1).enabled());
		assertTrue(item.notes().stream().anyMatch(note -> note.contains("created disabled")));
	}

	@Test
	public void ifEveryOperationNeedsJwtTheRouteIsDisabled() {
		OpenApiRouteItemDto item = plan(api("http://x:1", op(RouteMethod.GET, "/a", null, List.of(), SecurityKind.JWT)),
				endpointsRequest("/o", null)).items().get(0);

		assertFalse(item.enabled());
		assertNull(item.authMode());
		assertEquals(false, item.endpoints().get(0).enabled());
	}

	@Test
	public void theRouteOfTheEndpointsModeRequiresTheHeadersEveryOperationRequiresAndSaysSoForTheRest() {
		OpenApiRouteItemDto item = plan(api("http://x:1", op(RouteMethod.GET, "/a", null, List.of("X-Tenant", "X-Only-A")),
				op(RouteMethod.POST, "/b", null, List.of("x-tenant"))), endpointsRequest("/o", null)).items().get(0);

		assertEquals(List.of("X-Tenant"), item.requiredHeaders());
		assertTrue(item.notes().stream().anyMatch(note -> note.contains("X-Only-A")));
	}

	@Test
	public void apiKeyOnAPartOfTheOperationsSecuresTheWholeRouteAndWarnsAboutThePublicOnes() {
		OpenApiRouteItemDto item = plan(api("http://x:1", op(RouteMethod.GET, "/a", null, List.of()),
				op(RouteMethod.POST, "/a", null, List.of(), SecurityKind.API_KEY)), endpointsRequest("/o", null)).items().get(0);

		assertEquals(AuthMode.API_KEY, item.authMode());
		assertTrue(item.notes().stream().anyMatch(note -> note.contains("public")));
	}

	@Test
	public void importingTheSameDocumentAgainInEndpointsModeIsSkipped() {
		ParsedApiDto doc = api("http://x:1", op(RouteMethod.GET, "/a", null, List.of()), op(RouteMethod.GET, "/b", null, List.of()));
		OpenApiRouteItemDto first = plan(doc, endpointsRequest("/o", null)).items().get(0);

		OpenApiPlanDto again = planner.plan(doc, endpointsRequest("/o", null), Set.of("orders-api"),
				Map.of(OpenApiPlannerImpl.routeKey(first.path(), List.of()), "orders-api"));

		assertEquals(OpenApiItemStatus.EXISTING, again.items().get(0).status());
		assertEquals("orders-api", again.items().get(0).name());
		assertEquals(0, again.newCount());
	}

	@Test
	public void theEndpointsModeNeedsAPrefixOrABasePathAndAvoidsPathsThatCannotBeRouted() {
		assertThrows(ServicioException.class, () -> plan(api("http://x:1", op(RouteMethod.GET, "/a", null, List.of())),
				endpointsRequest("", null)));
		OpenApiRouteItemDto item = plan(api("http://x:1", op(RouteMethod.GET, "/a", null, List.of()),
				op(RouteMethod.GET, "/with space", null, List.of())), endpointsRequest("/o", null)).items().get(0);
		assertEquals(1, item.endpoints().size());
		assertTrue(item.notes().stream().anyMatch(note -> note.contains("/with space")));
	}

	@Test
	public void theEndpointsModeWarnsWhenOneOfItsPathsOverlapsAnExistingRoute() {
		OpenApiRouteItemDto item = planner.plan(api("http://x:1", op(RouteMethod.GET, "/list", null, List.of())),
				endpointsRequest("/orders", null), Set.of(),
				Map.of(OpenApiPlannerImpl.routeKey("/orders/**", List.of()), "orders-microservices")).items().get(0);

		assertTrue(item.notes().stream().anyMatch(note -> note.contains("orders-microservices")));
	}

	@Test
	public void theOperationsThePublicDocumentLeavesPublicGetTheirOwnEndpointWithoutAuthentication() {
		OpenApiRouteItemDto item = plan(api("http://x:1", op(RouteMethod.GET, "/orders", "list", List.of(), SecurityKind.API_KEY),
				op(RouteMethod.GET, "/health", "health", List.of()), op(RouteMethod.POST, "/orders", "create", List.of(), SecurityKind.API_KEY),
				op(RouteMethod.GET, "/status", "status", List.of())), endpointsRequest("/o", null)).items().get(0);

		assertEquals(AuthMode.API_KEY, item.authMode());
		assertEquals(3, item.endpoints().size());
		// the secured operations of one path share an endpoint that uses the authentication of the route
		assertEquals("/orders", item.endpoints().get(0).path());
		assertEquals(List.of(RouteMethod.GET, RouteMethod.POST), item.endpoints().get(0).methods());
		assertNull(item.endpoints().get(0).authMode());
		// the public ones are public endpoints
		assertEquals("/health", item.endpoints().get(1).path());
		assertEquals(AuthMode.NONE, item.endpoints().get(1).authMode());
		assertEquals(AuthMode.NONE, item.endpoints().get(2).authMode());
		assertEquals("/o/orders,/o/health,/o/status", item.path());
		assertTrue(item.notes().stream().anyMatch(note -> note.contains("2 operation(s) are public")));
		assertTrue(item.notes().stream().noneMatch(note -> note.contains("whole route asks")));
	}

	@Test
	public void nothingIsOverriddenWhenNoOperationNeedsTheKeyOrTheSecurityIsNotApplied() {
		OpenApiRouteItemDto open = plan(api("http://x:1", op(RouteMethod.GET, "/a", null, List.of()),
				op(RouteMethod.GET, "/b", null, List.of())), endpointsRequest("/o", null)).items().get(0);
		assertTrue(open.endpoints().stream().allMatch(endpoint -> endpoint.authMode() == null));

		OpenApiImportRequestDto notApplied = new OpenApiImportRequestDto(null, "x", "/o", OpenApiImportMode.ENDPOINTS, null, null, false, null);
		OpenApiRouteItemDto without = plan(api("http://x:1", op(RouteMethod.GET, "/a", null, List.of(), SecurityKind.API_KEY),
				op(RouteMethod.GET, "/b", null, List.of())), notApplied).items().get(0);
		assertNull(without.authMode());
		assertTrue(without.endpoints().stream().allMatch(endpoint -> endpoint.authMode() == null));
	}

	@Test
	public void anEndpointThatNeedsJwtStaysDisabledAndNeverBecomesPublic() {
		OpenApiRouteItemDto item = plan(api("http://x:1", op(RouteMethod.GET, "/a", null, List.of(), SecurityKind.API_KEY),
				op(RouteMethod.GET, "/pub", null, List.of()), op(RouteMethod.DELETE, "/a", null, List.of(), SecurityKind.JWT)),
				endpointsRequest("/o", null)).items().get(0);

		com.juniverse.admin.gateway.dto.RouteEndpointRequestDto disabled = item.endpoints().stream()
				.filter(endpoint -> !endpoint.enabled()).findFirst().orElseThrow();
		assertEquals(List.of(RouteMethod.DELETE), disabled.methods());
		assertNull(disabled.authMode());
	}
}
