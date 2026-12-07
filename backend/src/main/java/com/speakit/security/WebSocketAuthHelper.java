package com.speakit.security;

import com.speakit.tts.service.WSTicketService;
import com.speakit.user.entity.User;
import com.speakit.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Optional;

/**
 * Shared WebSocket handshake authenticator supporting one-time WSTicketService
 * tickets and JWT tokens with sessionVersion and active-account checks.
 */
@Component
@RequiredArgsConstructor
public class WebSocketAuthHelper {

    public enum Status {
        OK,
        MISSING_AUTH,
        INVALID_TOKEN,
        SESSION_REVOKED,
        USER_NOT_FOUND,
        USER_INACTIVE
    }

    public record AuthResult(Status status, @Nullable User user) {
        public boolean isAuthenticated() {
            return status == Status.OK && user != null;
        }
    }

    private final WSTicketService wsTicketService;
    private final JwtService jwtService;
    private final UserRepository userRepository;

    public boolean hasAuthParam(@Nullable String query) {
        return extractParam(query, "ticket") != null || extractParam(query, "token") != null;
    }

    public AuthResult authenticate(@Nullable String query) {
        if (query == null) {
            return new AuthResult(Status.MISSING_AUTH, null);
        }

        String ticket = extractParam(query, "ticket");
        if (ticket != null) {
            String username = wsTicketService != null ? wsTicketService.consumeTicket(ticket) : null;
            if (username == null || username.isBlank()) {
                return new AuthResult(Status.INVALID_TOKEN, null);
            }
            return loadActiveUser(username, null, false);
        }

        String token = extractParam(query, "token");
        if (token != null) {
            String username;
            Long tokenVersion;
            try {
                username = jwtService.extractUsername(token);
                tokenVersion = jwtService.extractSessionVersion(token);
            } catch (Exception e) {
                return new AuthResult(Status.INVALID_TOKEN, null);
            }
            if (username == null || username.isBlank()) {
                return new AuthResult(Status.INVALID_TOKEN, null);
            }
            return loadActiveUser(username, tokenVersion, true);
        }

        return new AuthResult(Status.MISSING_AUTH, null);
    }

    private AuthResult loadActiveUser(String username, @Nullable Long tokenVersion, boolean checkSessionVersion) {
        Optional<User> userOpt = userRepository.findByUsername(username.toLowerCase(Locale.ROOT));
        if (userOpt.isEmpty()) {
            return new AuthResult(Status.USER_NOT_FOUND, null);
        }
        User user = userOpt.get();
        if (!user.isActive()) {
            return new AuthResult(Status.USER_INACTIVE, null);
        }
        if (checkSessionVersion && user.getSessionVersion() != null) {
            if (tokenVersion == null || tokenVersion.longValue() != user.getSessionVersion().longValue()) {
                return new AuthResult(Status.SESSION_REVOKED, null);
            }
        }
        return new AuthResult(Status.OK, user);
    }

    public @Nullable String extractParam(@Nullable String query, String paramName) {
        if (query == null) {
            return null;
        }
        for (String param : query.split("&")) {
            int idx = param.indexOf('=');
            if (idx > 0 && param.substring(0, idx).equals(paramName)) {
                String value = param.substring(idx + 1);
                return value.isEmpty() ? null : value;
            }
        }
        return null;
    }
}
