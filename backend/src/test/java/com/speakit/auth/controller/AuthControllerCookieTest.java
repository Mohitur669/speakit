package com.speakit.auth.controller;

import com.speakit.auth.dto.AuthResponse;
import com.speakit.auth.service.AuthService;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerCookieTest {

    @Test
    void login_issuesHttpOnlySecureSameSiteLaxCookie() throws Exception {
        AuthService authService = mock(AuthService.class);
        when(authService.login(any())).thenReturn(AuthResponse.builder()
                .token("jwt-secret-token")
                .username("alice")
                .sessionVersion(1L)
                .sessionDurationMs(7_200_000L)
                .build());

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(authService, mock(UserService.class))).build();

        mockMvc.perform(post("/api/auth/login")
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
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(authService, mock(UserService.class))).build();

        mockMvc.perform(post("/api/auth/logout")
                        .header("X-Forwarded-Proto", "https"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                        containsString("speakit_auth="),
                        containsString("Max-Age=0"),
                        containsString("HttpOnly"),
                        containsString("SameSite=Lax")
                )));
    }
}
