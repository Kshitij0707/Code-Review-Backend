package com.kshitij.aicodereview.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kshitij.aicodereview.common.exception.EmailAlreadyExistsException;
import com.kshitij.aicodereview.user.dto.UpdateProfileRequest;
import com.kshitij.aicodereview.user.entity.User;
import com.kshitij.aicodereview.user.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserServiceTests {

    @Mock
    private UserRepository users;
    @InjectMocks
    private UserService userService;

    @Test
    void retrievesProfileForAuthenticatedUserId() {
        User user = new User("Person", "person@example.com", "hash");
        when(users.findById(user.getId())).thenReturn(Optional.of(user));

        assertEquals(user.getEmail(), userService.getProfile(user.getId()).email());
    }

    @Test
    void rejectsEmailAlreadyOwnedByAnotherUser() {
        User user = new User("Person", "person@example.com", "hash");
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        when(users.existsByEmail("other@example.com")).thenReturn(true);

        assertThrows(EmailAlreadyExistsException.class,
                () -> userService.updateProfile(user.getId(),
                        new UpdateProfileRequest("Person", "Other@example.com")));
    }

    @Test
    void updatingProfileNormalizesEmail() {
        User user = new User("Person", "person@example.com", "hash");
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        when(users.saveAndFlush(user)).thenReturn(user);

        userService.updateProfile(user.getId(), new UpdateProfileRequest("New Name", "NEW@example.com"));

        assertEquals("new@example.com", user.getEmail());
        verify(users).saveAndFlush(user);
    }
}

