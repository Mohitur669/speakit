package com.speakit.auth.controller;
import com.speakit.auth.dto.VerifyEmailRequest;
import com.speakit.auth.dto.ResetPasswordRequest;
import com.speakit.auth.dto.ResendOtpRequest;
import com.speakit.auth.dto.ForgotPasswordRequest;
import com.speakit.auth.dto.AuthResponse;
import com.speakit.auth.dto.AuthRequest;
import com.speakit.security.JwtAuthenticationFilter;
import com.speakit.shared.aspect.RateLimitAction;
import com.speakit.shared.aspect.RateLimited;
import com.speakit.auth.service.AuthService;
import com.speakit.user.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.groups.Default;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Public REST controller managing user authentication lifecycles.
 * 
 * Provides endpoints for:
 * - User registration
 * - JWT-based login
 * - Secure logout (session invalidation)
 * - Platform health checks (ping)
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final UserService userService;

    public AuthController(AuthService authService, UserService userService) {
        this.authService = authService;
        this.userService = userService;
    }

    /**
     * Registers a new user account and returns an initial authentication token.
     */
    @RateLimited(action = RateLimitAction.AUTH)
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(
            @Validated({Default.class, AuthRequest.OnRegister.class}) @RequestBody AuthRequest request) {
        return ResponseEntity.ok(authService.register(request));
    }

    /**
     * Authenticates existing users and provisions a new JWT session.
     * Triggers concurrent session invalidation internally.
     */
    @RateLimited(action = RateLimitAction.AUTH)
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody AuthRequest request, HttpServletRequest httpRequest) {
        return JwtAuthenticationFilter.okWithAuthCookie(authService.login(request), httpRequest);
    }

    @RateLimited(action = RateLimitAction.OTP_VERIFY)
    @PostMapping("/verify-email")
    public ResponseEntity<AuthResponse> verifyEmail(@Valid @RequestBody VerifyEmailRequest request, HttpServletRequest httpRequest) {
        return JwtAuthenticationFilter.okWithAuthCookie(authService.verifyEmail(request), httpRequest);
    }

    @RateLimited(action = RateLimitAction.OTP_RESEND)
    @PostMapping("/resend-otp")
    public ResponseEntity<Void> resendOtp(@Valid @RequestBody ResendOtpRequest request) {
        authService.resendOtp(request);
        return ResponseEntity.ok().build();
    }

    @RateLimited(action = RateLimitAction.PASSWORD_RESET)
    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request);
        return ResponseEntity.ok().build();
    }

    @RateLimited(action = RateLimitAction.PASSWORD_RESET)
    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok().build();
    }

    /**
     * Retrieves the current authenticated user's profile and subscription status.
     */
    @GetMapping("/me")
    public ResponseEntity<AuthResponse> getMe() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = (auth != null) ? auth.getName() : "";
        return ResponseEntity.ok(userService.getUserProfile(username));
    }

    /**
     * Lightweight endpoint for Render spin-down prevention and basic health monitoring.
     */
    @RateLimited(action = RateLimitAction.PING)
    @GetMapping(value = "/ping", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> ping() {
        return ResponseEntity.ok("OK");
    }

    /**
     * Invalidates the current user's session globally by incrementing their session_version.
     */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest httpRequest) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = (auth != null) ? auth.getName() : "";
        authService.logout(username);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE,
                        JwtAuthenticationFilter.buildAuthCookie("", 0L, httpRequest).toString())
                .build();
    }

    /**
     * Issues a short-lived ticket for secure WebSocket handshakes.
     */
    @PostMapping("/ws-ticket")
    public ResponseEntity<Map<String, String>> getWSTicket() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = (auth != null) ? auth.getName() : "";
        String ticket = authService.issueWSTicket(username);
        return ResponseEntity.ok(Map.of("ticket", ticket));
    }

    @RateLimited(action = RateLimitAction.PUBLIC)
    @GetMapping("/check-username")
    public ResponseEntity<Boolean> checkUsername(@RequestParam String username) {
        return ResponseEntity.ok(authService.isUsernameTaken(username));
    }

    @RateLimited(action = RateLimitAction.PUBLIC)
    @GetMapping("/check-email")
    public ResponseEntity<Boolean> checkEmail(@RequestParam String email) {
        return ResponseEntity.ok(authService.isEmailTaken(email));
    }

    @RateLimited(action = RateLimitAction.PUBLIC)
    @GetMapping("/check-phone")
    public ResponseEntity<Boolean> checkPhone(@RequestParam String phone) {
        return ResponseEntity.ok(authService.isPhoneTaken(phone));
    }
}
