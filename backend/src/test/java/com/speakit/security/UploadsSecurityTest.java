package com.speakit.security;

import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.config.WebMvcConfig;
import com.speakit.stt.repository.LiveSessionTurnRepository;
import com.speakit.stt.repository.SpeechToTextRequestRepository;
import com.speakit.tts.controller.HistoryController;
import com.speakit.tts.entity.TtsHistory;
import com.speakit.tts.repository.TtsHistoryRepository;
import com.speakit.tts.service.AudioStorageService;
import com.speakit.tts.service.ElevenLabsService;
import com.speakit.tts.service.PollyService;
import com.speakit.tts.service.SarvamService;
import com.speakit.user.repository.UserRepository;
import com.speakit.user.repository.UserSessionProjection;
import com.speakit.user.service.UserSessionCacheService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        classes = UploadsSecurityTest.TestApp.class,
        properties = {
                "spring.main.banner-mode=off",
                "cors.allowed-origins=http://localhost:4200"
        }
)
@AutoConfigureMockMvc
class UploadsSecurityTest {

    @Configuration
    @EnableAutoConfiguration(exclude = {
            DataSourceAutoConfiguration.class,
            HibernateJpaAutoConfiguration.class,
            FlywayAutoConfiguration.class
    })
    @Import({SecurityConfig.class, WebMvcConfig.class, JwtAuthenticationFilter.class, HistoryController.class})
    static class TestApp {}

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean private JwtService jwtService;
    @MockitoBean private UserSessionCacheService userSessionCacheService;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private AuthenticationProvider authenticationProvider;

    @MockitoBean private TtsHistoryRepository ttsHistoryRepository;
    @MockitoBean private SpeechToTextRequestRepository speechToTextRequestRepository;
    @MockitoBean private LiveSessionTurnRepository liveSessionTurnRepository;
    @MockitoBean private AudioStorageService audioStorageService;
    @MockitoBean private PollyService pollyService;
    @MockitoBean private ElevenLabsService elevenLabsService;
    @MockitoBean private SarvamService sarvamService;

    private final List<Path> createdFiles = List.of(
            Paths.get("uploads", "translate-audio", "test_secret_tts.mp3"),
            Paths.get("uploads", "transcribe-audio", "test_secret_stt.mp3"),
            Paths.get("uploads", "pdf-audio", "test_secret_pdf.mp3"),
            Paths.get("uploads", "avatars", "test_public_avatar.jpg")
    );

    @BeforeEach
    void setUp() throws Exception {
        for (Path p : createdFiles) {
            Files.createDirectories(p.getParent());
            Files.writeString(p, "SECRET_AUDIO_OR_AVATAR_BYTES");
        }
    }

    @AfterEach
    void tearDown() throws Exception {
        for (Path p : createdFiles) {
            Files.deleteIfExists(p);
        }
    }

    @Test
    void unauthenticatedRequestsToPrivateUploadAudioDirectories_areRejected() throws Exception {
        mockMvc.perform(get("/uploads/translate-audio/test_secret_tts.mp3"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/uploads/transcribe-audio/test_secret_stt.mp3"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/uploads/pdf-audio/test_secret_pdf.mp3"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unauthenticatedRequestToAvatars_remainsPermitted() throws Exception {
        mockMvc.perform(get("/uploads/avatars/test_public_avatar.jpg"))
                .andExpect(status().isOk());
    }

    @Test
    void authenticatedOwner_canStreamHistoryAudio() throws Exception {
        String token = "valid-owner-jwt";
        UserSessionProjection proj = mock(UserSessionProjection.class);
        when(proj.getId()).thenReturn(42L);
        when(proj.getSessionVersion()).thenReturn(1L);
        when(proj.getPlanType()).thenReturn(PlanType.PRO);
        when(proj.getSubscriptionStatus()).thenReturn(SubscriptionStatus.ACTIVE);
        when(proj.getPlanExpiry()).thenReturn(LocalDateTime.now().plusDays(10));
        when(proj.getRole()).thenReturn("USER");
        when(proj.getIsActive()).thenReturn(true);

        when(jwtService.extractUsername(token)).thenReturn("alice");
        when(jwtService.extractSessionVersion(token)).thenReturn(1L);
        when(jwtService.isTokenValid(eq(token), any())).thenReturn(true);
        when(userSessionCacheService.getUserSession("alice")).thenReturn(Optional.of(proj));

        TtsHistory history = TtsHistory.builder()
                .id(10L)
                .storageKey("translate-audio/u_42_sample.mp3")
                .audioUrl("/uploads/translate-audio/u_42_sample.mp3")
                .outputFormat("mp3")
                .build();
        when(ttsHistoryRepository.findByIdAndUserId(10L, 42L)).thenReturn(Optional.of(history));
        when(audioStorageService.buildPublicUrl("translate-audio/u_42_sample.mp3")).thenReturn(null);
        when(audioStorageService.getAudioInputStream("translate-audio/u_42_sample.mp3", "/uploads/translate-audio/u_42_sample.mp3"))
                .thenReturn(new ByteArrayInputStream("OWNER_AUDIO_BYTES".getBytes()));

        mockMvc.perform(get("/api/history/10/audio").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().bytes("OWNER_AUDIO_BYTES".getBytes()));
    }
}
