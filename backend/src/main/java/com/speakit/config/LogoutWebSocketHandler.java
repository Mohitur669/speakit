package com.speakit.config;

import com.speakit.security.WebSocketAuthHelper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

@Component
@Slf4j
public class LogoutWebSocketHandler extends TextWebSocketHandler {

    private final WebSocketAuthHelper webSocketAuthHelper;
    // shortcut: single-node Coolify deployment (1 backend replica), fan out force-logout events via Redis Pub/Sub when scaling past 1 replica
    private final Map<String, Set<WebSocketSession>> userSessions = new ConcurrentHashMap<>();

    public LogoutWebSocketHandler(WebSocketAuthHelper webSocketAuthHelper) {
        this.webSocketAuthHelper = webSocketAuthHelper;
    }

    public void notifyLogout(String username) {
        Set<WebSocketSession> sessions = userSessions.get(username);
        if (sessions != null) {
            sessions.forEach(session -> {
                if (session.isOpen()) {
                    try {
                        session.sendMessage(new TextMessage("LOGOUT"));
                    } catch (IOException e) {
                        log.error("Failed to send WS message: {}", e.getMessage());
                    }
                }
            });
        }
    }

    public Map<String, Set<WebSocketSession>> getUserSessions() {
        return userSessions;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        String query = session.getUri() != null ? session.getUri().getQuery() : null;
        WebSocketAuthHelper.AuthResult auth = webSocketAuthHelper.authenticate(query);

        if (auth.isAuthenticated()) {
            String username = auth.user().getUsername();
            userSessions.computeIfAbsent(username, k -> new CopyOnWriteArraySet<>()).add(session);
            log.info("WS Connected: {} (Total sessions: {})", username, userSessions.get(username).size());
        } else {
            log.warn("Unauthorized Logout WebSocket handshake attempt ({}) from IP {}", auth.status(), session.getRemoteAddress());
            session.close(CloseStatus.POLICY_VIOLATION.withReason("Authentication required (valid ticket or active token)"));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        userSessions.keySet().forEach(username ->
                userSessions.computeIfPresent(username, (u, set) -> {
                    if (set.remove(session)) {
                        log.info("WS Disconnected: {}", u);
                    }
                    return set.isEmpty() ? null : set;
                })
        );
    }
}
