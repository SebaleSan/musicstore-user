package com.duoc.user.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.duoc.user.dto.UserCreateRequest;
import com.duoc.user.model.Role;
import com.duoc.user.repository.UserRepository;
import com.duoc.user.service.UserService;

@ExtendWith(MockitoExtension.class)
@DisplayName("Initial accounts")
class InitialAccountsTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserService userService;

    @Test
    @DisplayName("Should create the admin and two customers when the table is empty")
    void shouldCreateInitialAccounts() {
        given(userRepository.count()).willReturn(0L);

        accounts("Admin_123!", "User1_123!", "User2_123!").run();

        ArgumentCaptor<UserCreateRequest> created = ArgumentCaptor.forClass(UserCreateRequest.class);
        then(userService).should(times(3)).createUser(created.capture());
        assertEquals(List.of(
                new UserCreateRequest("admin", "admin@musicstore.test", "Admin_123!", Role.ADMIN),
                new UserCreateRequest("user1", "user1@musicstore.test", "User1_123!", Role.USER),
                new UserCreateRequest("user2", "user2@musicstore.test", "User2_123!", Role.USER)),
                created.getAllValues());
    }

    @Test
    @DisplayName("Should not create accounts when some already exist")
    void shouldSkipWhenAccountsExist() {
        given(userRepository.count()).willReturn(3L);

        accounts("Admin_123!", "User1_123!", "User2_123!").run();

        then(userService).should(never()).createUser(any(UserCreateRequest.class));
    }

    @ParameterizedTest
    @CsvSource({
            "'', User1_123!, User2_123!",
            "Admin_123!, short, User2_123!",
            "Admin_123!, User1_123!, ''"
    })
    @DisplayName("Should not create accounts when a seed password is missing or too short")
    void shouldSkipWhenSeedPasswordIsWeak(String admin, String userOne, String userTwo) {
        given(userRepository.count()).willReturn(0L);

        accounts(admin, userOne, userTwo).run();

        then(userService).should(never()).createUser(any(UserCreateRequest.class));
    }

    private InitialAccounts accounts(String admin, String userOne, String userTwo) {
        return new InitialAccounts(userRepository, userService, admin, userOne, userTwo);
    }
}
