package com.duoc.user.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.duoc.user.dto.PasswordFormat;
import com.duoc.user.dto.RegisterRequest;
import com.duoc.user.dto.UserResponse;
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
@DisplayName("Password rules sent directly to the API")
class PasswordRulesTest {

    private static final String STRONG = "Clave123!";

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

    @ParameterizedTest(name = "Should reject \"{0}\" on registration")
    @ValueSource(strings = {"clave123!", "CLAVE123!", "Clave!!!!", "Clave1234", "Clave 123!", "Cl1!"})
    void shouldRejectWeakPasswordOnRegistration(String password) throws Exception {
        expectPasswordRejected(post("/api/auth/register")
                .content(json("\"username\":\"newuser\",\"email\":\"new@musicstore.test\",\"password\":\"" + password + "\"")));
    }

    @Test
    @DisplayName("Should register when the password meets every rule")
    void shouldRegisterWithStrongPassword() throws Exception {
        given(userService.register(any(RegisterRequest.class)))
                .willReturn(new UserResponse(9L, "newuser", "new@musicstore.test", Role.USER));

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json("\"username\":\"newuser\",\"email\":\"new@musicstore.test\",\"password\":\"" + STRONG + "\"")))
                .andExpect(status().isCreated());

        then(userService).should().register(new RegisterRequest("newuser", "new@musicstore.test", STRONG));
    }

    @ParameterizedTest(name = "Should reject \"{0}\" as the new profile password")
    @ValueSource(strings = {"clave123!", "Clave1234"})
    void shouldRejectWeakPasswordOnProfileUpdate(String password) throws Exception {
        expectPasswordRejected(put("/api/auth/profile").header(HttpHeaders.AUTHORIZATION, userBearer)
                .content(json("\"email\":\"user1@musicstore.test\",\"password\":\"" + password + "\"")));
    }

    @Test
    @DisplayName("Should change the profile password when it meets every rule")
    void shouldUpdateProfileWithStrongPassword() throws Exception {
        given(userService.updateProfile(eq("user1"), any()))
                .willReturn(new UserResponse(2L, "user1", "user1@musicstore.test", Role.USER));

        mockMvc.perform(put("/api/auth/profile").header(HttpHeaders.AUTHORIZATION, userBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("\"email\":\"user1@musicstore.test\",\"password\":\"" + STRONG + "\"")))
                .andExpect(status().isOk());

        then(userService).should().updateProfile(eq("user1"), any());
    }

    @Test
    @DisplayName("Should reject a weak password when an admin creates a user")
    void shouldRejectWeakPasswordOnAdminCreate() throws Exception {
        expectPasswordRejected(post("/api/users").header(HttpHeaders.AUTHORIZATION, adminBearer)
                .content(json("\"username\":\"staff\",\"email\":\"staff@musicstore.test\",\"password\":\"clave1234\",\"role\":\"USER\"")));
    }

    @Test
    @DisplayName("Should reject a weak password when an admin updates a user")
    void shouldRejectWeakPasswordOnAdminUpdate() throws Exception {
        expectPasswordRejected(put("/api/users/2").header(HttpHeaders.AUTHORIZATION, adminBearer)
                .content(json("\"email\":\"user1@musicstore.test\",\"password\":\"CLAVE1234\",\"role\":\"USER\"")));
    }

    private void expectPasswordRejected(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.password").value(PasswordFormat.MESSAGE));
    }

    private static String json(String fields) {
        return "{" + fields + "}";
    }
}
