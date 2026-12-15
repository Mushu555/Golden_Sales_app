package com.goldensales.auth;

import com.goldensales.auth.user.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class UserAdminServiceTests {

    @Test
    void adminCannotDemoteThemselves() {
        UserRepository repository = mock(UserRepository.class);
        User admin = new User("Admin", "admin@example.com", "hash", Role.ADMIN);
        when(repository.findById(1L)).thenReturn(Optional.of(admin));

        UserAdminService service = new UserAdminService(repository);

        var exception = assertThrows(ResponseStatusException.class,
                () -> service.update(1L, new UpdateUserRequest("USER", null), "ADMIN@example.com"));
        assertEquals(409, exception.getStatusCode().value());
        verify(repository, never()).save(any());
    }

    @Test
    void adminCanPromoteAnotherUser() {
        UserRepository repository = mock(UserRepository.class);
        User staff = new User("Staff", "staff@example.com", "hash");
        when(repository.findById(2L)).thenReturn(Optional.of(staff));
        when(repository.save(staff)).thenReturn(staff);

        UserAdminService service = new UserAdminService(repository);
        AdminUserResponse result = service.update(2L, new UpdateUserRequest("ADMIN", null), "admin@example.com");

        assertEquals("ADMIN", result.role());
    }
}
