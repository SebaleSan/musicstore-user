package com.duoc.user.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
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
import com.duoc.user.dto.LoginRequest;
import com.duoc.user.dto.LoginResponse;
import com.duoc.user.dto.ProfileUpdateRequest;
import com.duoc.user.dto.UserResponse;
import com.duoc.user.error.BusinessExceptionHandler;
import com.duoc.user.model.Role;
import com.duoc.user.security.JwtConfig;
import com.duoc.user.security.SecurityConfig;
import com.duoc.user.security.TokenService;
import com.duoc.user.service.UserService;

@WebMvcTest(controllers = {AuthController.class, UserController.class}, properties = {
        "jwt.secret=test-secret-with-at-least-32-bytes!!",
        "jwt.issuer=musicstore-user",
        "jwt.ttl-minutes=60"
})
@Import({SecurityConfig.class, JwtConfig.class, TokenService.class})
@DisplayName("Authentication endpoints with JWT")
class AuthControllerTest {

    private static final UserResponse USER_ONE = new UserResponse(2L, "user1", "user1@musicstore.test", Role.USER);
    private static final String PROFILE_BODY = "{\"email\":\"user1@musicstore.test\"}";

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
    @DisplayName("Should return a token when logging in without a previous token")
    void shouldReturnTokenOnPublicLogin() throws Exception {
        given(userService.login(any(LoginRequest.class)))
                .willReturn(new LoginResponse("token-value", Instant.parse("2026-12-08T16:30:00Z"), USER_ONE));

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"user1\",\"password\":\"User1_1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("token-value"))
                .andExpect(jsonPath("$.user.role").value("USER"));

        then(userService).should().login(new LoginRequest("user1", "User1_1234"));
    }

    @Test
    @DisplayName("Should not log in with wrong credentials")
    void shouldNotLoginWithWrongCredentials() throws Exception {
        given(userService.login(any(LoginRequest.class)))
                .willThrow(new BusinessExceptionHandler(HttpStatus.UNAUTHORIZED, "Usuario o contraseña incorrectos"));

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"user1\",\"password\":\"Wrong_1234\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Usuario o contraseña incorrectos"));

        then(userService).should().login(any(LoginRequest.class));
    }

    @Test
    @DisplayName("Should not log in when the username is blank")
    void shouldNotLoginWithBlankUsername() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"\",\"password\":\"User1_1234\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should not update the profile without a token")
    void shouldNotUpdateProfileWithoutToken() throws Exception {
        mockMvc.perform(put("/api/auth/profile").contentType(MediaType.APPLICATION_JSON).content(PROFILE_BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should update the profile of the user named in the token")
    void shouldUpdateProfileOfTokenOwner() throws Exception {
        given(userService.updateProfile(eq("user1"), any(ProfileUpdateRequest.class))).willReturn(USER_ONE);

        mockMvc.perform(put("/api/auth/profile").header(HttpHeaders.AUTHORIZATION, userBearer)
                        .contentType(MediaType.APPLICATION_JSON).content(PROFILE_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("user1"));

        then(userService).should().updateProfile(eq("user1"), any(ProfileUpdateRequest.class));
    }

    @Test
    @DisplayName("Should not let a USER token list users")
    void shouldNotListUsersWithUserToken() throws Exception {
        mockMvc.perform(get("/api/users").header(HttpHeaders.AUTHORIZATION, userBearer))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should let an ADMIN token list users")
    void shouldListUsersWithAdminToken() throws Exception {
        given(userService.listUsers()).willReturn(List.of(USER_ONE));

        mockMvc.perform(get("/api/users").header(HttpHeaders.AUTHORIZATION, adminBearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("user1"));

        then(userService).should().listUsers();
    }

    @Test
    @DisplayName("Should not accept a tampered token")
    void shouldNotAcceptTamperedToken() throws Exception {
        mockMvc.perform(get("/api/users").header(HttpHeaders.AUTHORIZATION, adminBearer + "x"))
                .andExpect(status().isUnauthorized());
    }
}
