package ru.mirea.project.backend.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.project.backend.repository.UserAccountRepository;
import ru.mirea.project.backend.security.SessionService;
import ru.mirea.project.backend.security.TokenService;

class LoginSessionsTest {
  @Test
  void limitsFailedLoginsPerRemoteAddressWithoutIssuingSessions() {
    var users = mock(UserAccountRepository.class);
    var encoder = mock(PasswordEncoder.class);
    var tokens = mock(TokenService.class);
    var sessions = mock(SessionService.class);
    when(users.findByUsername("unknown")).thenReturn(Optional.empty());
    when(encoder.encode(anyString())).thenReturn("dummy-hash");
    when(encoder.matches(anyString(), anyString())).thenReturn(false);
    var service = new LoginSessions(users, encoder, tokens, sessions, new AuthService(users, encoder));
    for (int i = 0; i < 10; i++) {
      var failure =
          assertThrows(
              ResponseStatusException.class,
              () -> service.login("unknown", "wrong-password", "test-ip"));
      assertEquals(HttpStatus.UNAUTHORIZED, failure.getStatusCode());
    }
    var limited =
        assertThrows(
            ResponseStatusException.class,
            () -> service.login("unknown", "wrong-password", "test-ip"));
    assertEquals(HttpStatus.TOO_MANY_REQUESTS, limited.getStatusCode());
    verifyNoInteractions(tokens, sessions);
    var otherAddress =
        assertThrows(
            ResponseStatusException.class,
            () -> service.login("unknown", "wrong-password", "other-ip"));
    assertEquals(HttpStatus.UNAUTHORIZED, otherAddress.getStatusCode());
  }
}
