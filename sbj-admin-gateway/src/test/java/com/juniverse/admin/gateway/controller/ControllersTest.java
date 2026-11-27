package com.juniverse.admin.gateway.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.juniverse.admin.gateway.dto.ApiKeyCreatedDto;
import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.dto.RouteDto;
import com.juniverse.admin.gateway.dto.RouteSecurityDto;
import com.juniverse.admin.gateway.enums.AuthMode;
import com.juniverse.admin.gateway.exception.GlobalExceptionHandler;
import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.service.ApiKeyService;
import com.juniverse.admin.gateway.service.RouteSecurityService;
import com.juniverse.admin.gateway.service.RouteService;
import com.juniverse.admin.gateway.util.Constants;

/**
 * Unit tests of the REST layer: serialization, validation, status codes and
 * error bodies, with the services mocked.
 */
public class ControllersTest {

	private RouteService routeService;

	private ApiKeyService apiKeyService;

	private RouteSecurityService routeSecurityService;

	private MockMvc mockMvc;

	@BeforeEach
	public void setUp() {
		routeService = mock(RouteService.class);
		apiKeyService = mock(ApiKeyService.class);
		routeSecurityService = mock(RouteSecurityService.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new RouteController(routeService), new ApiKeyController(apiKeyService),
				new RouteSecurityController(routeSecurityService)).setControllerAdvice(new GlobalExceptionHandler())
				.build();
	}

	private static RouteDto route(Long id) {
		return new RouteDto(id, "project-a", "/a/**", "http://a", true, List.of(), 0, null, 0, false, "", "", List.of(), Instant.parse("2026-01-01T00:00:00Z"), null);
	}

	@Test
	public void listsRoutes() throws Exception {
		when(routeService.findAll(0, 20)).thenReturn(new PageDto<>(List.of(route(1L)), 0, 20, 1, 1));

		mockMvc.perform(get(Constants.ROUTES_PATH)).andExpect(status().isOk())
				.andExpect(jsonPath("$.content", hasSize(1))).andExpect(jsonPath("$.content[0].name").value("project-a"))
				.andExpect(jsonPath("$.totalElements").value(1));
	}

	@Test
	public void createsARouteAnswering201WithItsLocation() throws Exception {
		when(routeService.create(any())).thenReturn(route(5L));

		mockMvc.perform(post(Constants.ROUTES_PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"project-a\",\"path\":\"/a/**\",\"uri\":\"http://a\"}"))
				.andExpect(status().isCreated())
				.andExpect(header().string("Location", containsString(Constants.ROUTES_PATH + "/5")))
				.andExpect(jsonPath("$.id").value(5));
	}

	@Test
	public void invalidBodyAnswers400ListingTheFields() throws Exception {
		mockMvc.perform(post(Constants.ROUTES_PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"\",\"path\":\"no-slash\",\"uri\":\"ftp://x\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value(Constants.VALIDATION_FAILED_MESSAGE))
				.andExpect(jsonPath("$.errors", hasSize(3)))
				.andExpect(jsonPath("$.path").value(Constants.ROUTES_PATH));
	}

	@Test
	public void malformedJsonAnswers400WithAGenericMessage() throws Exception {
		mockMvc.perform(post(Constants.ROUTES_PATH).contentType(MediaType.APPLICATION_JSON).content("{not json"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(Constants.MALFORMED_BODY_MESSAGE));
	}

	@Test
	public void invalidPageSizeAnswers400() throws Exception {
		mockMvc.perform(get(Constants.ROUTES_PATH).param("size", "0")).andExpect(status().isBadRequest());
		mockMvc.perform(get(Constants.ROUTES_PATH).param("size", "1000")).andExpect(status().isBadRequest());
	}

	@Test
	public void servicioExceptionKeepsItsStatusAndMessage() throws Exception {
		when(routeService.findById(9L)).thenThrow(ServicioException.notFound(Constants.ROUTE_LABEL, 9L));
		when(routeService.create(any())).thenThrow(ServicioException.conflict("A route named 'x' already exists"));

		mockMvc.perform(get(Constants.ROUTES_PATH + "/9")).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("Route not found with id 9"))
				.andExpect(jsonPath("$.error").value("Not Found"));
		mockMvc.perform(post(Constants.ROUTES_PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"x\",\"path\":\"/x\",\"uri\":\"http://x\"}")).andExpect(status().isConflict());
	}

	@Test
	public void databaseConstraintViolationAnswers409WithoutLeakingDetails() throws Exception {
		when(routeService.create(any())).thenThrow(new DataIntegrityViolationException("Duplicate entry 'x' for key 'uk_secret_detail'"));

		mockMvc.perform(post(Constants.ROUTES_PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"x\",\"path\":\"/x\",\"uri\":\"http://x\"}")).andExpect(status().isConflict())
				.andExpect(jsonPath("$.message").value(Constants.DATA_INTEGRITY_MESSAGE))
				.andExpect(content().string(not(containsString("uk_secret_detail"))));
	}

	@Test
	public void unexpectedFailureAnswers500WithAGenericMessage() throws Exception {
		when(routeService.findById(1L)).thenThrow(new IllegalStateException("secret internal detail"));

		mockMvc.perform(get(Constants.ROUTES_PATH + "/1")).andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.message").value(Constants.INTERNAL_ERROR_MESSAGE))
				.andExpect(content().string(not(containsString("secret internal detail"))));
	}

	@Test
	public void unknownMethodKeepsItsStatusCode() throws Exception {
		mockMvc.perform(put(Constants.ROUTES_PATH)).andExpect(status().isMethodNotAllowed())
				.andExpect(jsonPath("$.status").value(405));
	}

	@Test
	public void deleteAnswers204() throws Exception {
		mockMvc.perform(delete(Constants.ROUTES_PATH + "/3")).andExpect(status().isNoContent());

		verify(routeService).delete(3L);
	}

	@Test
	public void generatedApiKeyIsReturnedOnlyByTheCreateEndpoint() throws Exception {
		when(apiKeyService.create(any())).thenReturn(
				new ApiKeyCreatedDto(7L, "project-a", "sbj_secretvalue", null, true, Instant.parse("2026-01-01T00:00:00Z")));

		mockMvc.perform(post(Constants.API_KEYS_PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"routeName\":\"project-a\"}")).andExpect(status().isCreated())
				.andExpect(header().string("Location", containsString(Constants.API_KEYS_PATH + "/7")))
				.andExpect(jsonPath("$.apiKey").value("sbj_secretvalue"));
	}

	@Test
	public void apiKeyWithAPastExpirationIsRejected() throws Exception {
		mockMvc.perform(post(Constants.API_KEYS_PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"routeName\":\"project-a\",\"expirationDatetime\":\"2020-01-01T00:00:00Z\"}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("expirationDatetime"));
	}

	@Test
	public void routeSecurityResponsesNeverContainTheJwtKey() throws Exception {
		when(routeSecurityService.create(any())).thenReturn(new RouteSecurityDto(1L, "a", AuthMode.JWT,
				com.juniverse.admin.gateway.enums.JwtAlgorithm.HS256, true, true, null, null));

		mockMvc.perform(post(Constants.ROUTE_SECURITIES_PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"routeName\":\"a\",\"authMode\":\"JWT\",\"jwtAlgorithm\":\"HS256\","
						+ "\"jwtKey\":\"0123456789-0123456789-0123456789-ab\"}"))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.jwtKeyConfigured").value(true))
				.andExpect(content().string(not(containsString("0123456789"))))
				.andExpect(jsonPath("$.jwtKey").doesNotExist());
		verify(routeSecurityService).create(any());
	}

	@Test
	public void unknownEnumValueAnswers400() throws Exception {
		mockMvc.perform(post(Constants.ROUTE_SECURITIES_PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"routeName\":\"a\",\"authMode\":\"MAGIC\"}")).andExpect(status().isBadRequest());
		verify(routeSecurityService, never()).create(any());
	}

}
