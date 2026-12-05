package com.speakit.tts.service;
import com.speakit.billing.service.SubscriptionService;

import com.speakit.tts.dto.TtsRequest;
import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.user.entity.User;
import com.speakit.tts.repository.TtsHistoryRepository;
import com.speakit.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TtsServiceTest {

    @Mock
    private SubscriptionService subscriptionService;
    @Mock
    private TtsHistoryRepository ttsHistoryRepository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TtsService ttsService;

    private User mockUser;

    @BeforeEach
    void setUp() {
        mockUser = new User();
        mockUser.setId(1L);
    }

    @Test
    void recordHistory_Success() {
        when(userRepository.getReferenceById(1L)).thenReturn(mockUser);
        
        ttsService.recordHistory(1L, "v1", "Voice", "NEURAL", "mp3", 100, "Hello");
        
        verify(ttsHistoryRepository, times(1)).save(any());
    }

    @Test
    void validatePlanAccess_ElevenLabs_Forbidden() {
        TtsRequest request = new TtsRequest();
        request.setVoiceId("eleven_voice");
        request.setElevenLabs(true);
        
        when(subscriptionService.canUseElevenLabs(any(), any(), any())).thenReturn(false);
        
        assertThrows(RuntimeException.class, () -> 
            ttsService.validatePlanAccess(PlanType.FREE, SubscriptionStatus.ACTIVE, LocalDateTime.now(), request, 1L)
        );
    }

    @Test
    void validatePlanAccess_Success() {
        TtsRequest request = new TtsRequest();
        request.setVoiceId("polly_voice");
        
        assertDoesNotThrow(() -> 
            ttsService.validatePlanAccess(PlanType.FREE, SubscriptionStatus.ACTIVE, LocalDateTime.now(), request, 1L)
        );
    }

    @Test
    void validatePlanAccess_MonthlyQuotaExceeded_Throws() {
        TtsRequest request = new TtsRequest();
        request.setVoiceId("polly_voice");
        request.setText("Hello world");

        java.time.LocalDate currentMonth = java.time.LocalDate.now().withDayOfMonth(1);
        com.speakit.user.repository.UsageLedgerProjection ledger = mock(com.speakit.user.repository.UsageLedgerProjection.class);
        when(ledger.getUsageMonth()).thenReturn(currentMonth);
        when(ledger.getTtsChars()).thenReturn(15000L);
        when(ledger.getSttChars()).thenReturn(0L);
        when(userRepository.findUsageLedgerById(1L)).thenReturn(java.util.Optional.of(ledger));
        doThrow(new IllegalStateException("Monthly character limit exceeded"))
                .when(subscriptionService)
                .validateMonthlyCharacterQuota(eq(15000L), eq(11), any(), any(), any());

        assertThrows(RuntimeException.class, () ->
                ttsService.validatePlanAccess(PlanType.PRO_PLUS, SubscriptionStatus.ACTIVE, LocalDateTime.now().plusDays(10), request, 1L)
        );
    }

    @Test
    void sumCharactersUsed_CombinesTtsAndStt() {
        java.time.LocalDate currentMonth = java.time.LocalDate.now().withDayOfMonth(1);
        com.speakit.user.repository.UsageLedgerProjection ledger = mock(com.speakit.user.repository.UsageLedgerProjection.class);
        when(ledger.getUsageMonth()).thenReturn(currentMonth);
        when(ledger.getTtsChars()).thenReturn(250L);
        when(ledger.getSttChars()).thenReturn(150L);
        when(userRepository.findUsageLedgerById(1L)).thenReturn(java.util.Optional.of(ledger));

        long total = ttsService.sumCharactersUsed(1L, LocalDateTime.now().minusDays(30));

        assertEquals(400L, total);
        verify(userRepository, times(1)).findUsageLedgerById(1L);
    }

    @Test
    void getUsageAnalytics_CalculatesBurnRateAndBreakdown() {
        java.time.LocalDate currentMonth = java.time.LocalDate.now().withDayOfMonth(1);
        com.speakit.user.repository.UsageLedgerProjection ledger = mock(com.speakit.user.repository.UsageLedgerProjection.class);
        when(ledger.getUsageMonth()).thenReturn(currentMonth);
        when(ledger.getTtsChars()).thenReturn(1500L);
        when(ledger.getSttChars()).thenReturn(500L);
        when(userRepository.findUsageLedgerById(1L)).thenReturn(java.util.Optional.of(ledger));

        when(subscriptionService.getMonthlyCharacterLimit(PlanType.PRO)).thenReturn(50000);

        var analytics = ttsService.getUsageAnalytics(1L, PlanType.PRO);

        assertNotNull(analytics);
        assertEquals("PRO", analytics.getPlan());
        assertEquals(50000L, analytics.getMonthlyLimit());
        assertEquals(2000L, analytics.getCharactersUsed());
        assertEquals(48000L, analytics.getCharactersRemaining());
        assertTrue(analytics.getBurnRatePerDay() >= 0);
        assertTrue(analytics.getProjectedDaysRemaining() > 0);
    }

    @Test
    void getUsageAnalytics_WithPlanExpiry_CalculatesCycleAverageUsage() {
        java.time.LocalDate currentMonth = java.time.LocalDate.now().withDayOfMonth(1);
        com.speakit.user.repository.UsageLedgerProjection ledger = mock(com.speakit.user.repository.UsageLedgerProjection.class);
        when(ledger.getUsageMonth()).thenReturn(currentMonth);
        when(ledger.getTtsChars()).thenReturn(11202L);
        when(ledger.getSttChars()).thenReturn(0L);
        when(userRepository.findUsageLedgerById(1L)).thenReturn(java.util.Optional.of(ledger));

        when(subscriptionService.getMonthlyCharacterLimit(PlanType.PRO_PLUS)).thenReturn(15000);

        // Expiry in 2 days (Nov 3) -> 28 days elapsed in a 30-day cycle
        java.time.LocalDateTime planExpiry = java.time.LocalDate.now().plusDays(2).atTime(23, 59, 59);

        var analytics = ttsService.getUsageAnalytics(1L, PlanType.PRO_PLUS, planExpiry);

        assertNotNull(analytics);
        assertEquals("PRO_PLUS", analytics.getPlan());
        assertEquals(15000L, analytics.getMonthlyLimit());
        assertEquals(11202L, analytics.getCharactersUsed());
        assertEquals(3798L, analytics.getCharactersRemaining());
        // 11202 / 28 = 400.1
        assertEquals(400.1, analytics.getBurnRatePerDay(), 0.5);
        assertEquals(2, analytics.getDaysRemainingInMonth());
        assertTrue(analytics.getProjectedDaysRemaining() >= 9.0);
    }

    @Test
    void getUsageAnalytics_WhenPlanExpired_FallsBackToFreeAndGroupsDailyUsage() {
        java.time.LocalDate currentMonth = java.time.LocalDate.now().withDayOfMonth(1);
        com.speakit.user.repository.UsageLedgerProjection ledger = mock(com.speakit.user.repository.UsageLedgerProjection.class);
        when(ledger.getUsageMonth()).thenReturn(currentMonth);
        when(ledger.getTtsChars()).thenReturn(900L);
        when(ledger.getSttChars()).thenReturn(0L);
        when(userRepository.findUsageLedgerById(1L)).thenReturn(java.util.Optional.of(ledger));
        when(subscriptionService.getMonthlyCharacterLimit(PlanType.FREE)).thenReturn(3000);

        LocalDateTime expiredAt = LocalDateTime.now().minusDays(2);
        var todayItem = com.speakit.tts.entity.TtsHistory.builder()
                .id(1L).characterCount(600).build();
        todayItem.setCreatedAt(LocalDateTime.now().withHour(10));
        var earlierItem = com.speakit.tts.entity.TtsHistory.builder()
                .id(2L).characterCount(300).build();
        earlierItem.setCreatedAt(currentMonth.atStartOfDay().plusHours(9));
        when(ttsHistoryRepository.findByUserIdAndCreatedAtGreaterThanEqualOrderByCreatedAtDesc(eq(1L), any()))
                .thenReturn(java.util.List.of(todayItem, earlierItem));

        var analytics = ttsService.getUsageAnalytics(1L, PlanType.PRO_PLUS, com.speakit.billing.entity.SubscriptionStatus.ACTIVE, expiredAt);

        assertEquals("FREE", analytics.getPlan());
        assertEquals(3000L, analytics.getMonthlyLimit());
        assertNotNull(analytics.getDailyUsage());
        assertFalse(analytics.getDailyUsage().isEmpty());
        assertEquals(600L, analytics.getDailyUsage().get(0).getCharactersUsed());
    }
}
