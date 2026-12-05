package com.speakit.auth.service;

import com.speakit.auth.repository.OtpVerificationRepository;
import com.speakit.auth.repository.PendingRegistrationRepository;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuthServiceSoftDeleteMaintenanceTest {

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

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                userRepository,
                pendingRegistrationRepository,
                passwordEncoder,
                jwtService,
                otpVerificationRepository,
                otpEmailSender,
                wsTicketService,
                webSocketConfig,
                ttsHistoryRepository,
                speechToTextRequestRepository,
                subscriptionService,
                avatarStorageService,
                userAvatarHistoryRepository,
                userSessionCacheService,
                liveSessionTurnRepository,
                subscriptionRepository,
                paymentRepository,
                logBackupAuditRepository,
                emailService,
                discordService
        );
    }

    @Test
    void purgeStaleUnverifiedAccounts_softDeletesExpiredRegistrationsAndOtps() {
        authService.purgeStaleUnverifiedAccounts();

        verify(pendingRegistrationRepository).expireStaleRegistrations(any());
        verify(pendingRegistrationRepository).softDeleteExpiredRegistrationsOlderThan(any(), any());
        verify(otpVerificationRepository).softDeleteExpiredOtps(any(), any());
    }
}
