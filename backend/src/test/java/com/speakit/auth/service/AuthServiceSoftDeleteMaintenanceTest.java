package com.speakit.auth.service;

import com.speakit.auth.repository.OtpVerificationRepository;
import com.speakit.auth.repository.PendingRegistrationRepository;
import com.speakit.billing.repository.PaymentRepository;
import com.speakit.billing.repository.SubscriptionRepository;
import com.speakit.notification.repository.LogBackupAuditRepository;
import com.speakit.notification.service.DiscordService;
import com.speakit.notification.service.EmailService;
import com.speakit.stt.repository.LiveSessionTurnRepository;
import com.speakit.stt.repository.SpeechToTextRequestRepository;
import com.speakit.tts.repository.TtsHistoryRepository;
import com.speakit.tts.service.AudioStorageService;
import com.speakit.user.repository.UserAvatarHistoryRepository;
import com.speakit.user.repository.UserRepository;
import com.speakit.user.service.AccountMaintenanceService;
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
    @Mock private OtpVerificationRepository otpVerificationRepository;
    @Mock private TtsHistoryRepository ttsHistoryRepository;
    @Mock private SpeechToTextRequestRepository speechToTextRequestRepository;
    @Mock private UserAvatarHistoryRepository userAvatarHistoryRepository;
    @Mock private LiveSessionTurnRepository liveSessionTurnRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private LogBackupAuditRepository logBackupAuditRepository;
    @Mock private UserSessionCacheService userSessionCacheService;
    @Mock private AvatarStorageService avatarStorageService;
    @Mock private AudioStorageService audioStorageService;
    @Mock private EmailService emailService;
    @Mock private DiscordService discordService;

    private AccountMaintenanceService accountMaintenanceService;

    @BeforeEach
    void setUp() {
        accountMaintenanceService = new AccountMaintenanceService(
                userRepository,
                pendingRegistrationRepository,
                passwordEncoder,
                otpVerificationRepository,
                ttsHistoryRepository,
                speechToTextRequestRepository,
                userAvatarHistoryRepository,
                liveSessionTurnRepository,
                subscriptionRepository,
                paymentRepository,
                logBackupAuditRepository,
                userSessionCacheService,
                avatarStorageService,
                audioStorageService,
                emailService,
                discordService
        );
    }

    @Test
    void purgeStaleUnverifiedAccounts_softDeletesExpiredRegistrationsAndOtps() {
        accountMaintenanceService.purgeStaleUnverifiedAccounts();

        verify(pendingRegistrationRepository).expireStaleRegistrations(any());
        verify(pendingRegistrationRepository).softDeleteExpiredRegistrationsOlderThan(any(), any());
        verify(otpVerificationRepository).softDeleteExpiredOtps(any(), any());
    }
}
