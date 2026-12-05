package com.speakit.auth.service;

import com.speakit.auth.dto.AuthResponse;
import com.speakit.auth.repository.OtpVerificationRepository;
import com.speakit.auth.repository.PendingRegistrationRepository;
import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.billing.repository.PaymentRepository;
import com.speakit.billing.repository.SubscriptionRepository;
import com.speakit.billing.service.SubscriptionService;
import com.speakit.config.WebSocketConfig;
import com.speakit.notification.repository.LogBackupAuditRepository;
import com.speakit.notification.service.DiscordService;
import com.speakit.notification.service.EmailService;
import com.speakit.notification.service.OtpEmailSender;
import com.speakit.security.JwtService;
import com.speakit.stt.repository.LiveSessionTurnRepository;
import com.speakit.stt.repository.SpeechToTextRequestRepository;
import com.speakit.tts.repository.TtsHistoryRepository;
import com.speakit.tts.service.WSTicketService;
import com.speakit.user.entity.User;
import com.speakit.user.repository.UsageLedgerProjection;
import com.speakit.user.repository.UserAvatarHistoryRepository;
import com.speakit.user.repository.UserRepository;
import com.speakit.user.service.AvatarStorageService;
import com.speakit.user.service.UserSessionCacheService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceUsageLedgerTest {

    @Mock private UserRepository userRepository;
    @Mock private PendingRegistrationRepository pendingRegistrationRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private OtpVerificationRepository otpVerificationRepository;
    @Mock private OtpEmailSender otpEmailSender;
    @Mock private WSTicketService wsTicketService;
    @Mock private WebSocketConfig webSocketConfig;
    @Mock private TtsHistoryRepository ttsHistoryRepository;
    @Mock private SpeechToTextRequestRepository speechToTextRequestRepository;
    @Mock private SubscriptionService subscriptionService;
    @Mock private AvatarStorageService avatarStorageService;
    @Mock private UserAvatarHistoryRepository userAvatarHistoryRepository;
    @Mock private UserSessionCacheService userSessionCacheService;
    @Mock private LiveSessionTurnRepository liveSessionTurnRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private LogBackupAuditRepository logBackupAuditRepository;
    @Mock private EmailService emailService;
    @Mock private DiscordService discordService;

    private AuthService authService;
    private User activeUser;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                userRepository, pendingRegistrationRepository, passwordEncoder, jwtService,
                otpVerificationRepository, otpEmailSender, wsTicketService, webSocketConfig,
                ttsHistoryRepository, speechToTextRequestRepository, subscriptionService,
                avatarStorageService, userAvatarHistoryRepository, userSessionCacheService,
                liveSessionTurnRepository, subscriptionRepository, paymentRepository,
                logBackupAuditRepository, emailService, discordService
        );
        activeUser = User.builder()
                .id(1L)
                .username("mohitur")
                .email("mohitur@example.com")
                .password("hashed")
                .role("ROLE_USER")
                .planType(PlanType.PRO_PLUS)
                .subscriptionStatus(SubscriptionStatus.ACTIVE)
                .planExpiry(LocalDateTime.now().plusYears(1))
                .sessionVersion(8L)
                .build();
        when(userRepository.findByUsername("mohitur")).thenReturn(Optional.of(activeUser));
        when(jwtService.generateToken(any(), any())).thenReturn("jwt-token");
        when(subscriptionService.hasActivePremiumAccess(any(), any(), any())).thenReturn(true);
        when(subscriptionService.getMonthlyCharacterLimit(PlanType.PRO_PLUS)).thenReturn(15000);
    }

    @Test
    void getUserProfile_resetsPreviousMonthLedgerInsteadOfLeakingOldUsage() {
        UsageLedgerProjection lastMonthLedger = mock(UsageLedgerProjection.class);
        when(lastMonthLedger.getUsageMonth()).thenReturn(LocalDate.now().withDayOfMonth(1).minusMonths(1));
        when(userRepository.findUsageLedgerById(1L)).thenReturn(Optional.of(lastMonthLedger));
        when(ttsHistoryRepository.sumCharactersUsedSince(eq(1L), any())).thenReturn(0L);
        when(speechToTextRequestRepository.sumCharactersUsedSince(eq(1L), any())).thenReturn(0L);

        AuthResponse profile = authService.getUserProfile("mohitur");

        assertEquals(0, profile.getCharactersUsed(),
                "Stale usage_month ledger from a previous month must not leak 82428 into current month");
        assertEquals(15000, profile.getCharacterLimit());
    }

    @Test
    void getUserProfile_returnsCurrentMonthHistoryWhenLedgerIsFromPreviousMonth() {
        UsageLedgerProjection lastMonthLedger = mock(UsageLedgerProjection.class);
        when(lastMonthLedger.getUsageMonth()).thenReturn(LocalDate.now().withDayOfMonth(1).minusMonths(1));
        when(userRepository.findUsageLedgerById(1L)).thenReturn(Optional.of(lastMonthLedger));
        when(ttsHistoryRepository.sumCharactersUsedSince(eq(1L), any())).thenReturn(240L);
        when(speechToTextRequestRepository.sumCharactersUsedSince(eq(1L), any())).thenReturn(60L);

        AuthResponse profile = authService.getUserProfile("mohitur");

        assertEquals(300, profile.getCharactersUsed());
    }

    @Test
    void getUserProfile_returnsLedgerSumWhenUsageMonthIsCurrentMonth() {
        UsageLedgerProjection currentMonthLedger = mock(UsageLedgerProjection.class);
        when(currentMonthLedger.getUsageMonth()).thenReturn(LocalDate.now().withDayOfMonth(1));
        when(currentMonthLedger.getTtsChars()).thenReturn(4200L);
        when(currentMonthLedger.getSttChars()).thenReturn(300L);
        when(userRepository.findUsageLedgerById(1L)).thenReturn(Optional.of(currentMonthLedger));

        AuthResponse profile = authService.getUserProfile("mohitur");

        assertEquals(4500, profile.getCharactersUsed());
    }
}
