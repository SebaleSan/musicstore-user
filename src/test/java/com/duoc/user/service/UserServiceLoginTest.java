package com.duoc.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import com.duoc.user.dto.LoginRequest;
import com.duoc.user.dto.LoginResponse;
import com.duoc.user.error.BusinessExceptionHandler;
import com.duoc.user.model.Role;
import com.duoc.user.model.User;
import com.duoc.user.repository.UserRepository;
import com.duoc.user.security.TokenService;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserService login")
class UserServiceLoginTest {

    private static final String HASH = "$2a$10$hash";
    private static final Instant EXPIRES_AT = Instant.parse("2026-12-09T13:00:00Z");

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TokenService tokenService;

    @InjectMocks
    private UserService userService;

    private User userOne;
    private Jwt jwt;

    @BeforeEach
    void setUp() {
        userOne = new User(2L, "user1", "user1@musicstore.test", HASH, Role.USER);
        jwt = Jwt.withTokenValue("token-value")
                .header("alg", "HS256")
                .subject("user1")
                .issuedAt(EXPIRES_AT.minusSeconds(3600))
                .expiresAt(EXPIRES_AT)
                .build();
    }

    @AfterEach
    void tearDown() {
        verifyNoMoreInteractions(userRepository, passwordEncoder, tokenService);
    }

    @Test
    @DisplayName("Should return a token and the profile when the credentials are valid")
    void shouldReturnTokenWhenCredentialsAreValid() {
        given(userRepository.findByUsername("user1")).willReturn(Optional.of(userOne));
        given(passwordEncoder.matches("User1_1234", HASH)).willReturn(true);
        given(tokenService.issue("user1", Role.USER)).willReturn(jwt);

        LoginResponse response = userService.login(new LoginRequest("user1", "User1_1234"));

        assertEquals("token-value", response.token());
        assertEquals(EXPIRES_AT, response.expiresAt());
        assertEquals("user1", response.user().username());
        then(userRepository).should().findByUsername("user1");
        then(passwordEncoder).should().matches("User1_1234", HASH);
        then(tokenService).should().issue("user1", Role.USER);
    }

    @Test
    @DisplayName("Should search the username trimmed and in lowercase")
    void shouldNormalizeUsernameBeforeSearching() {
        given(userRepository.findByUsername("user1")).willReturn(Optional.of(userOne));
        given(passwordEncoder.matches("User1_1234", HASH)).willReturn(true);
        given(tokenService.issue("user1", Role.USER)).willReturn(jwt);

        userService.login(new LoginRequest("  User1 ", "User1_1234"));

        then(userRepository).should().findByUsername("user1");
        then(passwordEncoder).should().matches("User1_1234", HASH);
        then(tokenService).should().issue("user1", Role.USER);
    }

    @Test
    @DisplayName("Should not issue a token when the password is wrong")
    void shouldNotIssueTokenWhenPasswordIsWrong() {
        given(userRepository.findByUsername("user1")).willReturn(Optional.of(userOne));
        given(passwordEncoder.matches("Wrong_1234", HASH)).willReturn(false);

        BusinessExceptionHandler error = assertThrows(BusinessExceptionHandler.class,
                () -> userService.login(new LoginRequest("user1", "Wrong_1234")));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
        then(userRepository).should().findByUsername("user1");
        then(passwordEncoder).should().matches("Wrong_1234", HASH);
    }

    @Test
    @DisplayName("Should not issue a token when the user does not exist")
    void shouldNotIssueTokenWhenUserDoesNotExist() {
        given(userRepository.findByUsername("ghost")).willReturn(Optional.empty());

        BusinessExceptionHandler error = assertThrows(BusinessExceptionHandler.class,
                () -> userService.login(new LoginRequest("ghost", "User1_1234")));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
        then(userRepository).should().findByUsername("ghost");
    }
}
