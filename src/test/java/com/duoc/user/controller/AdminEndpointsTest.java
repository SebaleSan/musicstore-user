package com.duoc.user.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import com.duoc.user.dto.UserCreateRequest;
import com.duoc.user.dto.UserResponse;
import com.duoc.user.dto.UserUpdateRequest;
import com.duoc.user.error.BusinessExceptionHandler;
import com.duoc.user.model.Role;
import com.duoc.user.security.JwtConfig;
import com.duoc.user.security.SecurityConfig;
import com.duoc.user.security.TokenService;
import com.duoc.user.service.UserService;

@WebMvcTest(controllers = {UserController.class, HealthCheckController.class}, properties = {
        "jwt.secret=test-secret-with-at-least-32-bytes!!",
        "jwt.issuer=musicstore-user",
        "jwt.ttl-minutes=60"
})
@Import({SecurityConfig.class, JwtConfig.class, TokenService.class})
@DisplayName("Account management endpoints")
class AdminEndpointsTest {

    private static final UserResponse USER_ONE = new UserResponse(2L, "user1", "user1@musicstore.test", Role.USER);
    private static final String NEW_ACCOUNT = """
            {"username":"nuevo","email":"nuevo@mail.cl","password":"Clave123!","role":"USER"}
            """;
    private static final String UPDATE_ACCOUNT = """
            {"email":"user1@musicstore.test","role":"ADMIN"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TokenService tokenService;

    @MockitoBean
    private UserService userService;

    private String userBearer;
    private String adminBearer;

    @BeforeEach
    void setUp() {
        userBearer = "Bearer " + tokenService.issue("user1", Role.USER).getTokenValue();
        adminBearer = "Bearer " + tokenService.issue("admin", Role.ADMIN).getTokenValue();
    }

    @AfterEach
    void tearDown() {
        verifyNoMoreInteractions(userService);
    }

    @Test
    @DisplayName("Should answer the health check without a token")
    void shouldAnswerHealthWithoutToken() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("active"));
    }

    @Test
    @DisplayName("Should deny any route outside the defined rules, even with a token")
    void shouldDenyUnknownRoutes() throws Exception {
        mockMvc.perform(get("/api/unknown").header(HttpHeaders.AUTHORIZATION, adminBearer))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should not let a USER token create, edit or delete accounts")
    void shouldNotLetUserManageAccounts() throws Exception {
        mockMvc.perform(post("/api/users").header(HttpHeaders.AUTHORIZATION, userBearer)
                        .contentType(MediaType.APPLICATION_JSON).content(NEW_ACCOUNT))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/users/1").header(HttpHeaders.AUTHORIZATION, userBearer)
                        .contentType(MediaType.APPLICATION_JSON).content(UPDATE_ACCOUNT))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/users/1").header(HttpHeaders.AUTHORIZATION, userBearer))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should let an ADMIN token see an account")
    void shouldGetAccountWithAdminToken() throws Exception {
        given(userService.find(2L)).willReturn(USER_ONE);

        mockMvc.perform(get("/api/users/2").header(HttpHeaders.AUTHORIZATION, adminBearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("user1"))
                .andExpect(jsonPath("$.password").doesNotExist());

        then(userService).should().find(2L);
    }

    @Test
    @DisplayName("Should let an ADMIN token create an account")
    void shouldCreateAccountWithAdminToken() throws Exception {
        given(userService.createUser(any(UserCreateRequest.class)))
                .willReturn(new UserResponse(5L, "nuevo", "nuevo@mail.cl", Role.USER));

        mockMvc.perform(post("/api/users").header(HttpHeaders.AUTHORIZATION, adminBearer)
                        .contentType(MediaType.APPLICATION_JSON).content(NEW_ACCOUNT))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5));

        then(userService).should().createUser(new UserCreateRequest("nuevo", "nuevo@mail.cl", "Clave123!", Role.USER));
    }

    @Test
    @DisplayName("Should not create an account with symbols in the username or without a role")
    void shouldNotCreateAccountWithInvalidData() throws Exception {
        mockMvc.perform(post("/api/users").header(HttpHeaders.AUTHORIZATION, adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"no-valido\",\"email\":\"nuevo@mail.cl\",\"password\":\"Clave123!\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.username")
                        .value("El nombre de usuario solo puede contener letras, números y guiones bajos"))
                .andExpect(jsonPath("$.fields.role").exists());
    }

    @Test
    @DisplayName("Should let an ADMIN token edit an account")
    void shouldUpdateAccountWithAdminToken() throws Exception {
        given(userService.updateUser(eq(2L), any(UserUpdateRequest.class)))
                .willReturn(new UserResponse(2L, "user1", "user1@musicstore.test", Role.ADMIN));

        mockMvc.perform(put("/api/users/2").header(HttpHeaders.AUTHORIZATION, adminBearer)
                        .contentType(MediaType.APPLICATION_JSON).content(UPDATE_ACCOUNT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));

        then(userService).should().updateUser(2L, new UserUpdateRequest("user1@musicstore.test", null, Role.ADMIN));
    }

    @Test
    @DisplayName("Should let an ADMIN token delete an account")
    void shouldDeleteAccountWithAdminToken() throws Exception {
        mockMvc.perform(delete("/api/users/2").header(HttpHeaders.AUTHORIZATION, adminBearer))
                .andExpect(status().isNoContent());

        then(userService).should().delete(2L);
    }

    @Test
    @DisplayName("Should explain why the last admin cannot be deleted")
    void shouldExplainLastAdminConflict() throws Exception {
        willThrow(new BusinessExceptionHandler(HttpStatus.CONFLICT, "No se puede eliminar el ultimo ADMIN"))
                .given(userService).delete(1L);

        mockMvc.perform(delete("/api/users/1").header(HttpHeaders.AUTHORIZATION, adminBearer))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("No se puede eliminar el ultimo ADMIN"));

        then(userService).should().delete(1L);
    }
}
