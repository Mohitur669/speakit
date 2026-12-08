package com.speakit.stt.controller;

import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.billing.service.SubscriptionService;
import com.speakit.parameter.service.SystemParameterService;
import com.speakit.shared.exception.GlobalExceptionHandler;
import com.speakit.stt.dto.SpeechToTextResult;
import com.speakit.stt.repository.LiveSessionTurnRepository;
import com.speakit.stt.repository.SpeechToTextRequestRepository;
import com.speakit.stt.service.SttService;
import com.speakit.stt.service.TranscriptExportService;
import com.speakit.stt.service.TranslationService;
import com.speakit.stt.validator.AudioFileValidator;
import com.speakit.user.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.SecurityFilterAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@SpringBootTest(
        classes = MultipartUploadLimitTest.TestApp.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.main.banner-mode=off",
                "spring.servlet.multipart.max-file-size=500MB",
                "spring.servlet.multipart.max-request-size=500MB"
        }
)
class MultipartUploadLimitTest {

    @Configuration
    @EnableAutoConfiguration(exclude = {
            DataSourceAutoConfiguration.class,
            HibernateJpaAutoConfiguration.class,
            FlywayAutoConfiguration.class,
            SecurityAutoConfiguration.class,
            ServletWebSecurityAutoConfiguration.class,
            SecurityFilterAutoConfiguration.class,
            UserDetailsServiceAutoConfiguration.class
    })
    @Import({SttController.class, GlobalExceptionHandler.class})
    static class TestApp {
        @Bean
        OncePerRequestFilter stubAuthContextFilter() {
            return new OncePerRequestFilter() {
                @Override
                protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                        throws ServletException, IOException {
                    req.setAttribute("userId", 1L);
                    req.setAttribute("planType", PlanType.PRO_PLUS);
                    req.setAttribute("subscriptionStatus", SubscriptionStatus.ACTIVE);
                    req.setAttribute("planExpiry", LocalDateTime.now().plusDays(10));
                    chain.doFilter(req, res);
                }
            };
        }
    }

    @LocalServerPort
    private int port;

    @MockitoBean private SttService sttService;
    @MockitoBean private SubscriptionService subscriptionService;
    @MockitoBean private AudioFileValidator fileValidator;
    @MockitoBean private SystemParameterService systemParameterService;
    @MockitoBean private TranslationService translationService;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private SpeechToTextRequestRepository speechToTextRequestRepository;
    @MockitoBean private LiveSessionTurnRepository liveSessionTurnRepository;
    @MockitoBean private TranscriptExportService transcriptExportService;

    private ResponseEntity<String> postLiveRecording(int sizeBytes) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        ByteArrayResource resource = new ByteArrayResource(new byte[sizeBytes]) {
            @Override
            public String getFilename() {
                return "live.webm";
            }
        };
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", resource);

        return new RestTemplate().postForEntity(
                "http://localhost:" + port + "/api/stt/transcribe-live",
                new HttpEntity<>(body, headers),
                String.class
        );
    }

    @Test
    void nineMbUploadToTranscribeLive_passesTomcatMultipartLimitAndReachesController() {
        when(systemParameterService.isFeatureEnabled("STT_ENABLED", true)).thenReturn(true);
        when(systemParameterService.isFeatureEnabled("LIVE_RECORDING_ENABLED", true)).thenReturn(true);
        when(subscriptionService.hasLiveRecording(any(), any(), any())).thenReturn(true);
        when(subscriptionService.getEffectivePlan(any(), any(), any())).thenReturn(PlanType.PRO_PLUS);
        when(subscriptionService.getMonthlyCharacterLimit(PlanType.PRO_PLUS)).thenReturn(10000);
        when(userRepository.tryConsumeSttChars(eq(1L), anyLong(), eq(10000L), any(LocalDate.class))).thenReturn(1);
        when(sttService.transcribe(any(), any(), eq(1L), any(), any()))
                .thenReturn(SpeechToTextResult.builder().transcript("ok").provider("SARVAM").build());

        ResponseEntity<String> response = postLiveRecording(9 * 1024 * 1024);
        assertEquals(HttpStatus.OK, response.getStatusCode());
    }

    @Test
    void elevenMbUploadToTranscribeLive_isHandledByControllerTenMbBusinessRule() {
        when(systemParameterService.isFeatureEnabled("STT_ENABLED", true)).thenReturn(true);
        when(systemParameterService.isFeatureEnabled("LIVE_RECORDING_ENABLED", true)).thenReturn(true);
        when(subscriptionService.hasLiveRecording(any(), any(), any())).thenReturn(true);
        when(subscriptionService.getEffectivePlan(any(), any(), any())).thenReturn(PlanType.PRO_PLUS);
        when(subscriptionService.getMonthlyCharacterLimit(PlanType.PRO_PLUS)).thenReturn(10000);
        when(userRepository.tryConsumeSttChars(eq(1L), anyLong(), eq(10000L), any(LocalDate.class))).thenReturn(1);

        HttpClientErrorException.BadRequest ex = assertThrows(HttpClientErrorException.BadRequest.class,
                () -> postLiveRecording(11 * 1024 * 1024));
        assertTrue(ex.getResponseBodyAsString().contains("Live recording size exceeds limit of 10MB."));
    }

    @Test
    void applicationPropertiesDefaults_matchHighestEnterpriseTier500Mb() throws Exception {
        java.util.Properties props = new java.util.Properties();
        try (var is = getClass().getClassLoader().getResourceAsStream("application.properties")) {
            props.load(is);
        }
        assertEquals("${MULTIPART_MAX_FILE_SIZE:500MB}", props.getProperty("spring.servlet.multipart.max-file-size"));
        assertEquals("${MULTIPART_MAX_REQUEST_SIZE:500MB}", props.getProperty("spring.servlet.multipart.max-request-size"));
    }
}
