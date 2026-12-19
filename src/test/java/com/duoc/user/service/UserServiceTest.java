package com.duoc.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.duoc.user.dto.ProfileUpdateRequest;
import com.duoc.user.dto.RegisterRequest;
import com.duoc.user.dto.UserCreateRequest;
import com.duoc.user.dto.UserResponse;
import com.duoc.user.dto.UserUpdateRequest;
import com.duoc.user.error.BusinessExceptionHandler;
import com.duoc.user.model.Role;
import com.duoc.user.model.User;
import com.duoc.user.repository.UserRepository;
import com.duoc.user.security.TokenService;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserService account rules")
class UserServiceTest {

    private static final String HASH = "$2a$10$hash";
    private static final String NEW_HASH = "$2a$10$new";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TokenService tokenService;

    @InjectMocks
    private UserService userService;

    private User admin;
    private User userOne;

    @BeforeEach
    void setUp() {
        admin = new User(1L, "admin", "admin@musicstore.test", HASH, Role.ADMIN);
        userOne = new User(2L, "user1", "user1@musicstore.test", HASH, Role.USER);
    }

    @Test
    @DisplayName("Should register a customer with the USER role, lowercase data and an encoded password")
    void shouldRegisterCustomerAsUser() {
        given(passwordEncoder.encode("Clave123!")).willReturn(HASH);
        given(userRepository.save(any(User.class))).willAnswer(call -> {
            User saved = call.getArgument(0);
            saved.setId(5L);
            return saved;
        });

        UserResponse response = userService.register(new RegisterRequest("Ana_Rock", "Ana@Mail.CL", "Clave123!"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        then(userRepository).should().save(saved.capture());
        assertEquals("ana_rock", saved.getValue().getUsername());
        assertEquals("ana@mail.cl", saved.getValue().getEmail());
        assertEquals(HASH, saved.getValue().getPassword());
        assertEquals(Role.USER, saved.getValue().getRole());
        assertEquals(5L, response.id());
    }

    @Test
    @DisplayName("Should not create an account when the username is taken")
    void shouldNotCreateAccountWithTakenUsername() {
        given(userRepository.existsByUsername("user1")).willReturn(true);

        BusinessExceptionHandler error = assertThrows(BusinessExceptionHandler.class,
                () -> userService.createUser(new UserCreateRequest("User1", "otro@mail.cl", "Clave123!", Role.USER)));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        then(passwordEncoder).should(never()).encode(anyString());
        then(userRepository).should(never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should not create an account when the email is taken")
    void shouldNotCreateAccountWithTakenEmail() {
        given(userRepository.existsByEmail("user1@musicstore.test")).willReturn(true);

        BusinessExceptionHandler error = assertThrows(BusinessExceptionHandler.class,
                () -> userService.createUser(new UserCreateRequest("nuevo", "USER1@musicstore.test", "Clave123!", Role.ADMIN)));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        assertEquals("Nombre de usuario o correo ya registrado", error.getMessage());
        then(userRepository).should(never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should list every account without exposing the password")
    void shouldListAccounts() {
        given(userRepository.findAll()).willReturn(List.of(admin, userOne));

        List<UserResponse> users = userService.listUsers();

        assertEquals(List.of(
                new UserResponse(1L, "admin", "admin@musicstore.test", Role.ADMIN),
                new UserResponse(2L, "user1", "user1@musicstore.test", Role.USER)), users);
    }

    @Test
    @DisplayName("Should find an account by id and by username")
    void shouldFindAccount() {
        given(userRepository.findById(2L)).willReturn(Optional.of(userOne));
        given(userRepository.findByUsername("user1")).willReturn(Optional.of(userOne));

        assertEquals("user1", userService.find(2L).username());
        assertEquals(2L, userService.findByUsername("user1").id());
    }

    @Test
    @DisplayName("Should return not found for an unknown account")
    void shouldReturnNotFoundForUnknownAccount() {
        given(userRepository.findById(9L)).willReturn(Optional.empty());

        BusinessExceptionHandler error = assertThrows(BusinessExceptionHandler.class, () -> userService.find(9L));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        assertEquals("Usuario no encontrado: 9", error.getMessage());
    }

    @Test
    @DisplayName("Should keep the current password when the profile update has none")
    void shouldKeepPasswordWhenProfileHasNone() {
        given(userRepository.findByUsername("user1")).willReturn(Optional.of(userOne));
        given(userRepository.existsByEmail("nuevo@mail.cl")).willReturn(false);
        given(userRepository.save(userOne)).willReturn(userOne);

        UserResponse response = userService.updateProfile("user1", new ProfileUpdateRequest("Nuevo@Mail.cl", null));

        assertEquals("nuevo@mail.cl", response.email());
        assertEquals(HASH, userOne.getPassword());
        then(passwordEncoder).should(never()).encode(anyString());
    }

    @Test
    @DisplayName("Should encode the new password of the profile")
    void shouldEncodeNewProfilePassword() {
        given(userRepository.findByUsername("user1")).willReturn(Optional.of(userOne));
        given(passwordEncoder.encode("Nueva123!")).willReturn(NEW_HASH);
        given(userRepository.save(userOne)).willReturn(userOne);

        userService.updateProfile("user1", new ProfileUpdateRequest("user1@musicstore.test", "Nueva123!"));

        assertEquals(NEW_HASH, userOne.getPassword());
        then(userRepository).should(never()).existsByEmail(anyString());
    }

    @Test
    @DisplayName("Should not let a profile take an email used by another account")
    void shouldNotTakeEmailOfAnotherAccountInProfile() {
        given(userRepository.findByUsername("user1")).willReturn(Optional.of(userOne));
        given(userRepository.existsByEmail("admin@musicstore.test")).willReturn(true);

        BusinessExceptionHandler error = assertThrows(BusinessExceptionHandler.class,
                () -> userService.updateProfile("user1", new ProfileUpdateRequest("admin@musicstore.test", null)));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        assertEquals("user1@musicstore.test", userOne.getEmail());
        then(userRepository).should(never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should let an admin change the role, email and password of an account")
    void shouldUpdateAccount() {
        given(userRepository.findById(2L)).willReturn(Optional.of(userOne));
        given(userRepository.existsByEmail("jefe@mail.cl")).willReturn(false);
        given(passwordEncoder.encode("Nueva123!")).willReturn(NEW_HASH);
        given(userRepository.save(userOne)).willReturn(userOne);

        UserResponse response = userService.updateUser(2L, new UserUpdateRequest("Jefe@Mail.cl", "Nueva123!", Role.ADMIN));

        assertEquals(Role.ADMIN, response.role());
        assertEquals("jefe@mail.cl", response.email());
        assertEquals(NEW_HASH, userOne.getPassword());
    }

    @Test
    @DisplayName("Should not let an admin give an account an email used by another one")
    void shouldNotTakeEmailOfAnotherAccountInUpdate() {
        given(userRepository.findById(2L)).willReturn(Optional.of(userOne));
        given(userRepository.existsByEmail("admin@musicstore.test")).willReturn(true);

        BusinessExceptionHandler error = assertThrows(BusinessExceptionHandler.class,
                () -> userService.updateUser(2L, new UserUpdateRequest("admin@musicstore.test", null, Role.USER)));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        then(userRepository).should(never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should not remove the ADMIN role from the last admin")
    void shouldNotDemoteLastAdmin() {
        given(userRepository.findById(1L)).willReturn(Optional.of(admin));
        given(userRepository.countByRole(Role.ADMIN)).willReturn(1L);

        BusinessExceptionHandler error = assertThrows(BusinessExceptionHandler.class,
                () -> userService.updateUser(1L, new UserUpdateRequest("admin@musicstore.test", null, Role.USER)));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        assertEquals("No se puede quitar el ultimo ADMIN", error.getMessage());
        assertEquals(Role.ADMIN, admin.getRole());
        then(userRepository).should(never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should remove the ADMIN role when another admin remains")
    void shouldDemoteAdminWhenAnotherRemains() {
        given(userRepository.findById(1L)).willReturn(Optional.of(admin));
        given(userRepository.countByRole(Role.ADMIN)).willReturn(2L);
        given(userRepository.save(admin)).willReturn(admin);

        UserResponse response = userService.updateUser(1L, new UserUpdateRequest("admin@musicstore.test", null, Role.USER));

        assertEquals(Role.USER, response.role());
        assertEquals(HASH, admin.getPassword());
    }

    @Test
    @DisplayName("Should not delete the last admin")
    void shouldNotDeleteLastAdmin() {
        given(userRepository.findById(1L)).willReturn(Optional.of(admin));
        given(userRepository.countByRole(Role.ADMIN)).willReturn(1L);

        BusinessExceptionHandler error = assertThrows(BusinessExceptionHandler.class, () -> userService.delete(1L));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        assertEquals("No se puede eliminar el ultimo ADMIN", error.getMessage());
        then(userRepository).should(never()).delete(any(User.class));
    }

    @Test
    @DisplayName("Should delete an admin when another admin remains")
    void shouldDeleteAdminWhenAnotherRemains() {
        given(userRepository.findById(1L)).willReturn(Optional.of(admin));
        given(userRepository.countByRole(Role.ADMIN)).willReturn(2L);

        userService.delete(1L);

        then(userRepository).should().delete(admin);
    }

    @Test
    @DisplayName("Should delete a customer account")
    void shouldDeleteCustomer() {
        given(userRepository.findById(2L)).willReturn(Optional.of(userOne));

        userService.delete(2L);

        then(userRepository).should().delete(userOne);
        then(userRepository).should(never()).countByRole(any(Role.class));
    }
}
