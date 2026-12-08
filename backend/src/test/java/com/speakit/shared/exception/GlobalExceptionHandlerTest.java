package com.speakit.shared.exception;

import com.speakit.shared.dto.ApiErrorResponse;
import com.speakit.stt.exception.SttException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler exceptionHandler;
    private MockHttpServletRequest request;
    private MockMvc mockMvc;

    @RestController
    static class FailingTestController {
        @GetMapping("/test/npe")
        public String throwNpe() {
            throw new NullPointerException("internal field t_users.secret_column was null");
        }

        @GetMapping("/test/db")
        public String throwDb() {
            throw new DataIntegrityViolationException("duplicate key violates constraint uq_t_users_email");
        }

        @GetMapping("/test/validation")
        public String throwValidation() {
            throw new IllegalArgumentException("Invalid voiceId supplied");
        }

        @GetMapping("/test/stt")
        public String throwStt() {
            throw new SttException("Unsupported audio format");
        }

        @GetMapping("/test/business")
        public String throwBusiness() {
            throw new BusinessException("Email already taken");
        }

        @GetMapping("/test/unverified")
        public String throwUnverified() {
            throw new BusinessException("EMAIL_NOT_VERIFIED:user@example.com");
        }

        @GetMapping("/test/bad-credentials")
        public String throwBadCredentials() {
            throw new org.springframework.security.authentication.BadCredentialsException("Invalid username or password");
        }
    }

    @BeforeEach
    void setUp() {
        exceptionHandler = new GlobalExceptionHandler();
        request = new MockHttpServletRequest();
        request.setRequestURI("/api/auth/login");
        mockMvc = MockMvcBuilders.standaloneSetup(new FailingTestController())
                .setControllerAdvice(exceptionHandler)
                .build();
    }

    @Test
    void handleHttpMediaTypeNotSupported_shouldReturn415() {
        HttpMediaTypeNotSupportedException ex = new HttpMediaTypeNotSupportedException(
                MediaType.APPLICATION_FORM_URLENCODED,
                List.of(MediaType.APPLICATION_JSON)
        );

        ResponseEntity<ApiErrorResponse> response = exceptionHandler.handleHttpMediaTypeNotSupported(ex, request);

        assertNotNull(response);
        assertEquals(HttpStatus.UNSUPPORTED_MEDIA_TYPE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(415, response.getBody().getStatus());
        assertEquals("Unsupported Media Type", response.getBody().getError());
        assertTrue(response.getBody().getMessage().contains("application/x-www-form-urlencoded"));
        assertEquals("/api/auth/login", response.getBody().getPath());
    }

    @Test
    void handleHttpRequestMethodNotSupported_shouldReturn405() {
        HttpRequestMethodNotSupportedException ex = new HttpRequestMethodNotSupportedException(
                "GET",
                List.of("POST")
        );

        ResponseEntity<ApiErrorResponse> response = exceptionHandler.handleHttpRequestMethodNotSupported(ex, request);

        assertNotNull(response);
        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(405, response.getBody().getStatus());
        assertEquals("Method Not Allowed", response.getBody().getError());
        assertTrue(response.getBody().getMessage().contains("GET"));
        assertEquals("/api/auth/login", response.getBody().getPath());
    }

    @Test
    void unexpectedNullPointerException_returns500WithGenericMessage() throws Exception {
        mockMvc.perform(get("/test/npe"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("An unexpected error occurred."))
                .andExpect(jsonPath("$.message", not(containsString("secret_column"))));
    }

    @Test
    void unexpectedDataIntegrityViolation_returns500WithoutLeakingSqlConstraint() throws Exception {
        mockMvc.perform(get("/test/db"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("An unexpected error occurred."))
                .andExpect(jsonPath("$.message", not(containsString("uq_t_users_email"))));
    }

    @Test
    void genuineValidationAndSttExceptions_stillReturn400WithMessage() throws Exception {
        mockMvc.perform(get("/test/validation"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid voiceId supplied"));

        mockMvc.perform(get("/test/stt"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Unsupported audio format"));

        mockMvc.perform(get("/test/business"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Email already taken"));

        mockMvc.perform(get("/test/unverified"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("EMAIL_NOT_VERIFIED"));
    }

    @Test
    void badCredentialsException_returns401Unauthorized() throws Exception {
        mockMvc.perform(get("/test/bad-credentials"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
    }
}
