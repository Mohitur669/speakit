package com.speakit.config;

import com.speakit.security.JwtService;
import com.speakit.security.WebSocketAuthHelper;
import com.speakit.tts.service.WSTicketService;
import com.speakit.user.entity.User;
import com.speakit.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import java.net.URI;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LogoutWebSocketHandlerTest {

    @Mock
    private WSTicketService wsTicketService;

    @Mock
    private JwtService jwtService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private WebSocketSession session;

    @Test
    void afterConnectionEstablished_revokedToken_isRejected() throws Exception {
        LogoutWebSocketHandler handler = new LogoutWebSocketHandler(
                new WebSocketAuthHelper(wsTicketService, jwtService, userRepository));
        when(session.getUri()).thenReturn(URI.create("ws://localhost/ws/logout?token=revoked-jwt"));
        when(jwtService.extractUsername("revoked-jwt")).thenReturn("alice");
        when(jwtService.extractSessionVersion("revoked-jwt")).thenReturn(1L);

        User alice = User.builder().username("alice").sessionVersion(2L).isActive(true).build();
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));

        handler.afterConnectionEstablished(session);

        verify(session).close(argThat(status -> status.getCode() == CloseStatus.POLICY_VIOLATION.getCode()));
    }

    @Test
    void afterConnectionClosed_removesEmptyUserEntryFromMap() throws Exception {
        LogoutWebSocketHandler handler = new LogoutWebSocketHandler(
                new WebSocketAuthHelper(wsTicketService, jwtService, userRepository));
        when(session.getUri()).thenReturn(URI.create("ws://localhost/ws/logout?ticket=t1"));
        when(wsTicketService.consumeTicket("t1")).thenReturn("alice");
        User alice = User.builder().username("alice").sessionVersion(1L).isActive(true).build();
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));

        handler.afterConnectionEstablished(session);
        org.junit.jupiter.api.Assertions.assertEquals(1, handler.getUserSessions().size());

        handler.afterConnectionClosed(session, CloseStatus.NORMAL);

        org.junit.jupiter.api.Assertions.assertTrue(handler.getUserSessions().isEmpty(),
                "Disconnected user with no remaining sessions must be evicted from userSessions map");
    }
}
