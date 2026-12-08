package com.speakit.auth.controller;

import com.speakit.auth.dto.AuthResponse;
import com.speakit.auth.service.AuthService;
import com.speakit.shared.exception.GlobalExceptionHandler;
import com.speakit.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerCookieTest {

    private MockMvc standaloneMockMvc(AuthService authService) {
        return MockMvcBuilders.standaloneSetup(new AuthController(authService, mock(UserService.class)))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void login_issuesHttpOnlySecureSameSiteLaxCookie() throws Exception {
        AuthService authService = mock(AuthService.class);
        when(authService.login(any())).thenReturn(AuthResponse.builder()
                .token("jwt-secret-token")
                .username("alice")
                .sessionVersion(1L)
                .sessionDurationMs(7_200_000L)
                .build());

        standaloneMockMvc(authService).perform(post("/api/auth/login")
                        .header("X-Forwarded-Proto", "https")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                        containsString("speakit_auth=jwt-secret-token"),
                        containsString("HttpOnly"),
                        containsString("Secure"),
                        containsString("SameSite=Lax"),
                        containsString("Path=/")
                )));
    }

    @Test
    void logout_expiresAuthCookie() throws Exception {
        AuthService authService = mock(AuthService.class);

        standaloneMockMvc(authService).perform(post("/api/auth/logout")
                        .header("X-Forwarded-Proto", "https"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                        containsString("speakit_auth="),
                        containsString("Max-Age=0"),
                        containsString("HttpOnly"),
                        containsString("SameSite=Lax")
                )));
    }

    @Test
    void register_withBlankEmailOrNullPassword_returnsBadRequest() throws Exception {
        AuthService authService = mock(AuthService.class);

        standaloneMockMvc(authService).perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"email\":\"   \",\"password\":null}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);
    }

    @Test
    void login_withNullPassword_returnsBadRequest() throws Exception {
        AuthService authService = mock(AuthService.class);

        standaloneMockMvc(authService).perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":null}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);
    }

    @Test
    void authOtpAndResetEndpoints_withInvalidPayloads_returnBadRequest() throws Exception {
        AuthService authService = mock(AuthService.class);
        MockMvc mockMvc = standaloneMockMvc(authService);

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\",\"otp\":\"123456\",\"newPassword\":null}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"\",\"otp\":\"\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/resend-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"bad\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"   \"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);
    }
}
