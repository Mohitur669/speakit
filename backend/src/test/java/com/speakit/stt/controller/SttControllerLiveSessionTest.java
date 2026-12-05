package com.speakit.stt.controller;

import com.speakit.billing.service.SubscriptionService;
import com.speakit.parameter.service.SystemParameterService;
import com.speakit.stt.dto.LiveSessionTurnDto;
import com.speakit.stt.dto.SaveLiveSessionRequest;
import com.speakit.stt.entity.SpeechToTextRequest;
import com.speakit.stt.repository.LiveSessionTurnRepository;
import com.speakit.stt.repository.SpeechToTextRequestRepository;
import com.speakit.stt.service.SttService;
import com.speakit.stt.service.TranscriptExportService;
import com.speakit.stt.service.TranslationService;
import com.speakit.stt.validator.AudioFileValidator;
import com.speakit.user.entity.User;
import com.speakit.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SttControllerLiveSessionTest {

    @Mock private SttService sttService;
    @Mock private SubscriptionService subscriptionService;
    @Mock private AudioFileValidator fileValidator;
    @Mock private SystemParameterService systemParameterService;
    @Mock private TranslationService translationService;
    @Mock private UserRepository userRepository;
    @Mock private SpeechToTextRequestRepository speechToTextRequestRepository;
    @Mock private LiveSessionTurnRepository liveSessionTurnRepository;
    @Mock private TranscriptExportService transcriptExportService;
    @Mock private HttpServletRequest httpRequest;

    private SttController controller;

    @BeforeEach
    void setUp() {
        controller = new SttController(
                sttService,
                subscriptionService,
                fileValidator,
                systemParameterService,
                translationService,
                userRepository,
                speechToTextRequestRepository,
                liveSessionTurnRepository,
                transcriptExportService
        );
    }

    @Test
    void saveLiveSession_softDeletesPriorTurnsWhenReplacingSessionTurns() {
        Long userId = 42L;
        when(httpRequest.getAttribute("userId")).thenReturn(userId);
        User userRef = User.builder().id(userId).build();
        when(userRepository.getReferenceById(userId)).thenReturn(userRef);

        SpeechToTextRequest existing = SpeechToTextRequest.builder()
                .id(77L)
                .user(userRef)
                .sessionId("sess-123")
                .build();
        when(speechToTextRequestRepository.findBySessionIdAndUserId("sess-123", userId))
                .thenReturn(Optional.of(existing));

        SaveLiveSessionRequest req = SaveLiveSessionRequest.builder()
                .sessionId("sess-123")
                .sessionType("SOLO")
                .transcript("Hello world")
                .turns(List.of(LiveSessionTurnDto.builder()
                        .turnIndex(0)
                        .speakerRole("SOLO")
                        .speakerName("Speaker")
                        .sourceLanguage("en-US")
                        .originalText("Hello world")
                        .characterCount(11)
                        .build()))
                .build();

        ResponseEntity<?> response = controller.saveLiveSession(req, httpRequest);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(liveSessionTurnRepository).softDeleteByRequestId(eq(77L), any());
        verify(liveSessionTurnRepository).saveAll(anyList());
    }
}
