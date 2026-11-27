package com.juniverse.admin.gateway.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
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

import java.security.Principal;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.juniverse.admin.gateway.dto.CurrentUserDto;
import com.juniverse.admin.gateway.dto.UserDto;
import com.juniverse.admin.gateway.enums.UserRole;
import com.juniverse.admin.gateway.exception.GlobalExceptionHandler;
import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.service.UserService;
import com.juniverse.admin.gateway.util.Constants;

/**
 * Unit tests of {@link UserController}: status codes, validation and that the password never comes back.
 */
public class UserControllerTest {

	private static final Principal ROOT = new UsernamePasswordAuthenticationToken("root", "n/a");

	private UserService userService;

	private MockMvc mockMvc;

	@BeforeEach
	public void setUp() {
		userService = mock(UserService.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new UserController(userService))
				.setControllerAdvice(new GlobalExceptionHandler()).build();
	}

	private static UserDto user() {
		return new UserDto(5L, "maria", UserRole.USER, true, Instant.parse("2026-01-01T00:00:00Z"), null);
	}

	@Test
	public void createsAUserAnswering201WithoutThePassword() throws Exception {
		when(userService.create(any())).thenReturn(user());

		mockMvc.perform(post(Constants.USERS_PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"maria\",\"password\":\"password-1\",\"role\":\"USER\"}"))
				.andExpect(status().isCreated()).andExpect(header().string("Location", "http://localhost/api/admin/gateway/users/5"))
				.andExpect(jsonPath("$.username").value("maria")).andExpect(jsonPath("$.role").value("USER"))
				.andExpect(jsonPath("$.password").doesNotExist()).andExpect(jsonPath("$.passwordHash").doesNotExist());
	}

	@Test
	public void rejectsAShortPasswordAndAnInvalidName() throws Exception {
		mockMvc.perform(post(Constants.USERS_PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"bad name\",\"password\":\"short\",\"role\":\"USER\"}"))
				.andExpect(status().isBadRequest());
		verify(userService, never()).create(any());
	}

	@Test
	public void answersTheConflictOfADuplicatedName() throws Exception {
		when(userService.create(any())).thenThrow(ServicioException.conflict(Constants.USERNAME_TAKEN_MESSAGE));

		mockMvc.perform(post(Constants.USERS_PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"maria\",\"password\":\"password-1\",\"role\":\"USER\"}"))
				.andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(Constants.USERNAME_TAKEN_MESSAGE));
	}

	@Test
	public void updatesAndDeletesPassingTheSignedInUser() throws Exception {
		when(userService.update(eq(5L), any(), eq("root"))).thenReturn(user());

		mockMvc.perform(put(Constants.USERS_PATH + "/5").principal(ROOT).contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"maria\",\"role\":\"USER\",\"active\":false}")).andExpect(status().isOk());
		mockMvc.perform(delete(Constants.USERS_PATH + "/5").principal(ROOT)).andExpect(status().isNoContent());

		verify(userService).delete(5L, "root");
	}

	@Test
	public void givesTheSignedInUser() throws Exception {
		when(userService.current("root")).thenReturn(new CurrentUserDto("root", UserRole.ADMIN));

		mockMvc.perform(get(Constants.CURRENT_USER_PATH).principal(ROOT)).andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("root")).andExpect(jsonPath("$.role").value("ADMIN"));
	}

	@Test
	public void changesAPasswordAnswering204AndRefusesWrongOnesWith401() throws Exception {
		String body = "{\"username\":\"maria\",\"currentPassword\":\"old-password\",\"newPassword\":\"new-password\"}";

		mockMvc.perform(post(Constants.CHANGE_PASSWORD_PATH).contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isNoContent()).andExpect(content().string(""));

		doThrow(new ServicioException(Constants.INVALID_CREDENTIALS_MESSAGE, HttpStatus.UNAUTHORIZED)).when(userService)
				.changePassword(any());
		mockMvc.perform(post(Constants.CHANGE_PASSWORD_PATH).contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value(Constants.INVALID_CREDENTIALS_MESSAGE));
	}

	@Test
	public void rejectsANewPasswordThatIsTooShort() throws Exception {
		mockMvc.perform(post(Constants.CHANGE_PASSWORD_PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"maria\",\"currentPassword\":\"old-password\",\"newPassword\":\"short\"}"))
				.andExpect(status().isBadRequest());
		verify(userService, never()).changePassword(any());
	}

}
