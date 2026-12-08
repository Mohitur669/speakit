package com.speakit.security;
import com.speakit.user.repository.UserSessionProjection;

/*
 * HTTP request filter validating JWT tokens and setting
 * Spring Security context for authenticated users.
 */
import com.speakit.auth.dto.AuthResponse;
import com.speakit.user.repository.UserRepository;
import com.speakit.user.service.UserSessionCacheService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String AUTH_COOKIE_NAME = "speakit_auth";

    private final JwtService jwtService;
    private final UserSessionCacheService userSessionCacheService;
    private final UserRepository userRepository;

    public static ResponseCookie buildAuthCookie(String token, long maxAgeSeconds, HttpServletRequest request) {
        boolean secure = request != null
                && (request.isSecure() || "https".equalsIgnoreCase(request.getHeader("X-Forwarded-Proto")));
        return ResponseCookie.from(AUTH_COOKIE_NAME, token != null ? token : "")
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path("/")
                .maxAge(maxAgeSeconds)
                .build();
    }

    public static ResponseEntity<AuthResponse> okWithAuthCookie(AuthResponse response, HttpServletRequest request) {
        if (response != null && response.getToken() != null && !response.getToken().isBlank()) {
            long maxAgeSeconds = Math.max(1L, response.getSessionDurationMs() / 1000L);
            return ResponseEntity.ok()
                    .header(HttpHeaders.SET_COOKIE,
                            buildAuthCookie(response.getToken(), maxAgeSeconds, request).toString())
                    .body(response);
        }
        return ResponseEntity.ok(response);
    }

    private static String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (AUTH_COOKIE_NAME.equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String path = request.getServletPath();
        if (path.equals("/api/auth/login") || path.equals("/api/auth/register") || path.equals("/api/contact") || path.startsWith("/ws/")) {
            filterChain.doFilter(request, response);
            return;
        }
        final String jwt = extractToken(request);
        final String username;
        if (jwt == null || jwt.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }
        try {
            username = jwtService.extractUsername(jwt);
        } catch (Exception e) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid token");
            return;
        }

        if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            // Fetch cached session version and plan type using in-memory Caffeine cache (avoids DB hit)
            UserSessionProjection userProj = userSessionCacheService.getUserSession(username).orElse(null);
            Long tokenSessionVersion = jwtService.extractSessionVersion(jwt);

            if (userProj == null) {
                userProj = userRepository.findSessionAndPlanByUsername(username).orElse(null);
            }

            if (userProj != null && userProj.getSessionVersion() != null) {
                if (tokenSessionVersion == null) {
                    log.warn("Rejected JWT missing sessionVersion claim for user {}", username);
                    response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid token");
                    return;
                }
                Long cachedVersion = userProj.getSessionVersion();
                if (tokenSessionVersion.longValue() != cachedVersion.longValue()) {
                    // Cache may be stale. Evict and fetch fresh projection directly from database
                    userSessionCacheService.evictSession(username);
                    UserSessionProjection freshProj = userRepository.findSessionAndPlanByUsername(username).orElse(null);
                    Long dbVersion = (freshProj != null) ? freshProj.getSessionVersion() : null;
                    if (freshProj != null && dbVersion != null && tokenSessionVersion.longValue() != dbVersion.longValue()) {
                        log.warn("Multi-login session eviction for user {}: tokenVer={}, dbVer={}", username, tokenSessionVersion, dbVersion);
                        response.setHeader("X-Logout-Reason", "MULTI_LOGIN");
                        response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Multiple logins detected");
                        return;
                    }
                    userProj = freshProj;
                }
            }

            if (userProj != null && !userProj.getIsActive()) {
                log.warn("Blocked HTTP request for deactivated account: {}", username);
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Account deactivated");
                return;
            }

            String rawRole = (userProj != null && userProj.getRole() != null && !userProj.getRole().isBlank())
                    ? userProj.getRole().trim()
                    : "USER";
            String roleName = rawRole.startsWith("ROLE_") ? rawRole.substring(5) : rawRole;
            UserDetails userDetails = org.springframework.security.core.userdetails.User.builder()
                    .username(username)
                    .password("") // Empty password as we don't need it for JWT auth
                    .roles(roleName)
                    .build();

            if (userProj != null && jwtService.isTokenValid(jwt, userDetails)) {
                UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                        userDetails,
                        null,
                        userDetails.getAuthorities()
                );
                authToken.setDetails(
                        new WebAuthenticationDetailsSource().buildDetails(request)
                );
                SecurityContextHolder.getContext().setAuthentication(authToken);

                // Pass access flag to request attributes to avoid DB hit in controllers
                request.setAttribute("planType", userProj.getPlanType());
                request.setAttribute("subscriptionStatus", userProj.getSubscriptionStatus());
                request.setAttribute("planExpiry", userProj.getPlanExpiry());
                request.setAttribute("userId", userProj.getId());
            }
        }
        filterChain.doFilter(request, response);
    }
}
