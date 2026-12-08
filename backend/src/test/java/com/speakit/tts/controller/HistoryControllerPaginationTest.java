package com.speakit.tts.controller;

import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.stt.entity.SpeechToTextRequest;
import com.speakit.stt.repository.SpeechToTextRequestRepository;
import com.speakit.tts.dto.TtsHistoryDto;
import com.speakit.tts.entity.TtsHistory;
import com.speakit.tts.repository.TtsHistoryRepository;
import com.speakit.user.entity.User;
import com.speakit.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest
class HistoryControllerPaginationTest {

    @Autowired
    private HistoryController historyController;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SpeechToTextRequestRepository sttRepository;

    @Autowired
    private TtsHistoryRepository ttsRepository;

    @Test
    void sttFilterAndUnifiedPagination_returnAccurateResultsEvenPast50NewerLiveSessions() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User user = User.builder()
                .username("hist_" + suffix)
                .email("hist_" + suffix + "@example.com")
                .password("hashed")
                .role("ROLE_USER")
                .planType(PlanType.PRO)
                .subscriptionStatus(SubscriptionStatus.ACTIVE)
                .emailVerified(true)
                .accountStatus("ACTIVE")
                .build();
        user = userRepository.saveAndFlush(user);
        final Long userId = user.getId();

        try {
            // Seed 5 older STT rows first so their updated_at/created_at precede the live sessions
            for (int i = 0; i < 5; i++) {
                sttRepository.saveAndFlush(SpeechToTextRequest.builder()
                        .user(user)
                        .provider("SARVAM")
                        .language("hi-IN")
                        .transcript("Older STT dictation " + i)
                        .processingMode("transcribe")
                        .originalFilename("audio_" + i + ".wav")
                        .status("SUCCESS")
                        .transcriptLength(21)
                        .build());
            }

            Thread.sleep(15);

            // Seed 55 newer LIVE sessions (exceeds the old hardcoded 50-row fetch cap)
            for (int i = 0; i < 55; i++) {
                sttRepository.saveAndFlush(SpeechToTextRequest.builder()
                        .user(user)
                        .provider("LIVE")
                        .language("en-IN")
                        .transcript("Live session transcript " + i)
                        .processingMode("conversation")
                        .originalFilename("Live Session " + i)
                        .status("SUCCESS")
                        .transcriptLength(25)
                        .build());
            }

            // Seed 10 TTS rows interleaved after
            for (int i = 0; i < 10; i++) {
                ttsRepository.saveAndFlush(TtsHistory.builder()
                        .user(user)
                        .voiceId("Joanna")
                        .voiceName("Joanna")
                        .voiceType("NEURAL")
                        .outputFormat("mp3")
                        .characterCount(12)
                        .textSnippet("TTS entry " + i)
                        .fullText("TTS entry " + i)
                        .build());
            }

            HttpServletRequest req = mock(HttpServletRequest.class);
            when(req.getAttribute("userId")).thenReturn(userId);

            // 1. STT filter page=0 must return all 5 older STT rows despite 55 newer LIVE sessions
            ResponseEntity<PagedModel<TtsHistoryDto>> sttResp = historyController.getHistory(req, 0, 10, "STT");
            assertNotNull(sttResp.getBody());
            List<TtsHistoryDto> sttItems = sttResp.getBody().getContent().stream().toList();
            assertEquals(5, sttItems.size(), "STT filter must find older STT rows past 55 newer LIVE rows");
            assertEquals(5, sttResp.getBody().getMetadata().totalElements());
            assertTrue(sttItems.stream().allMatch(dto -> "STT".equals(dto.getEngineType())));

            // 2. LIVE filter must report true totalElements=55 across pages
            ResponseEntity<PagedModel<TtsHistoryDto>> liveResp = historyController.getHistory(req, 5, 10, "LIVE");
            assertNotNull(liveResp.getBody());
            assertEquals(55, liveResp.getBody().getMetadata().totalElements());
            assertEquals(5, liveResp.getBody().getContent().size());

            // 3. ALL filter paged across all 7 pages (70 rows total = 5 STT + 55 LIVE + 10 TTS) must have zero gaps/duplicates
            Set<String> seenKeys = new HashSet<>();
            List<TtsHistoryDto> collected = new ArrayList<>();
            for (int page = 0; page < 7; page++) {
                ResponseEntity<PagedModel<TtsHistoryDto>> allResp = historyController.getHistory(req, page, 10, "ALL");
                assertNotNull(allResp.getBody());
                assertEquals(70, allResp.getBody().getMetadata().totalElements());
                List<TtsHistoryDto> pageItems = allResp.getBody().getContent().stream().toList();
                assertEquals(10, pageItems.size(), "Page " + page + " must contain 10 items");
                for (TtsHistoryDto item : pageItems) {
                    String uniqueKey = ("TTS".equals(item.getEngineType()) ? "TTS" : "STT") + ":" + item.getId();
                    assertTrue(seenKeys.add(uniqueKey), "Duplicate history row across ALL pages: " + uniqueKey);
                    collected.add(item);
                }
            }
            assertEquals(70, collected.size());
        } finally {
            sttRepository.hardDeleteAllByUserId(userId);
            ttsRepository.hardDeleteAllByUserId(userId);
            userRepository.hardDeleteById(userId);
        }
    }

    @Test
    void getHistory_clampsNegativePageAndExcessivePageSize() {
        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getAttribute("userId")).thenReturn(99999999L);

        ResponseEntity<PagedModel<TtsHistoryDto>> response = historyController.getHistory(req, -3, 10000, "TTS");

        assertNotNull(response.getBody());
        assertEquals(0, response.getBody().getMetadata().number(), "Negative page must clamp to 0");
        assertTrue(response.getBody().getMetadata().size() <= 100, "Excessive page size must clamp to <= 100");
    }
}
