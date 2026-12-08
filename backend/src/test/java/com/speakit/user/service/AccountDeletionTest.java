package com.speakit.user.service;

import com.speakit.auth.repository.OtpVerificationRepository;
import com.speakit.auth.repository.PendingRegistrationRepository;
import com.speakit.auth.service.AuthService;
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
import com.speakit.shared.repository.StorageObjectProjection;
import com.speakit.stt.repository.LiveSessionTurnRepository;
import com.speakit.stt.repository.SpeechToTextRequestRepository;
import com.speakit.tts.repository.TtsHistoryRepository;
import com.speakit.tts.service.AudioStorageService;
import com.speakit.tts.service.WSTicketService;
import com.speakit.user.controller.UserController;
import com.speakit.user.dto.DeleteAccountRequest;
import com.speakit.user.entity.User;
import com.speakit.user.repository.UserAvatarHistoryRepository;
import com.speakit.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.security.Principal;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountDeletionTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PendingRegistrationRepository pendingRegistrationRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private OtpVerificationRepository otpVerificationRepository;

    @Mock
    private OtpEmailSender otpEmailSender;

    @Mock
    private WSTicketService wsTicketService;

    @Mock
    private WebSocketConfig webSocketConfig;

    @Mock
    private TtsHistoryRepository ttsHistoryRepository;

    @Mock
    private SpeechToTextRequestRepository speechToTextRequestRepository;

    @Mock
    private SubscriptionService subscriptionService;

    @Mock
    private AvatarStorageService avatarStorageService;

    @Mock
    private UserAvatarHistoryRepository userAvatarHistoryRepository;

    @Mock
    private UserSessionCacheService userSessionCacheService;

    @Mock
    private LiveSessionTurnRepository liveSessionTurnRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private LogBackupAuditRepository logBackupAuditRepository;

    @Mock
    private EmailService emailService;

    @Mock
    private DiscordService discordService;

    @Mock
    private AudioStorageService audioStorageService;

    private AccountMaintenanceService accountMaintenanceService;
    private UserController userController;
    private User testUser;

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

        userController = new UserController(mock(UserService.class), accountMaintenanceService, mock(AuthService.class));

        testUser = User.builder()
                .id(101L)
                .username("testuser")
                .email("testuser@speakit.com")
                .fullName("Test User")
                .password("$2a$10$hashedPassword")
                .avatarUrl("https://r2.speakit.local/avatars/101.png")
                .planType(PlanType.PRO)
                .subscriptionStatus(SubscriptionStatus.ACTIVE)
                .sessionVersion(1L)
                .build();
    }

    @Test
    @DisplayName("Cascading account deletion hard-purges DB records (including soft-deleted) and concurrently deletes all R2 objects per DPDP Act")
    void testCascadingAccountDeletion_Successful() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("ValidPassword123!", "$2a$10$hashedPassword")).thenReturn(true);
        when(userAvatarHistoryRepository.findAllStorageObjectsIncludingDeletedByUserId(101L))
                .thenReturn(java.util.List.of(storageObj("avatars/101_old.png", "https://r2.speakit.local/avatars/101_old.png")));
        when(ttsHistoryRepository.findAllStorageObjectsIncludingDeletedByUserId(101L))
                .thenReturn(java.util.List.of(
                        storageObj("translate-audio/u_101/clip1.mp3", "https://r2.speakit.local/translate-audio/u_101/clip1.mp3"),
                        storageObj("translate-audio/u_101/clip2.mp3", "https://r2.speakit.local/translate-audio/u_101/clip2.mp3")
                ));
        when(speechToTextRequestRepository.findAllStorageObjectsIncludingDeletedByUserId(101L))
                .thenReturn(java.util.List.of(
                        storageObj("transcribe-audio/u_101/rec1.wav", "https://r2.speakit.local/transcribe-audio/u_101/rec1.wav")
                ));

        Map<String, String> response = accountMaintenanceService.deleteAccount(
                "testuser", DeleteAccountRequest.builder().password("ValidPassword123!").build());

        assertNotNull(response);
        assertEquals("DELETED", response.get("status"));

        // 1. Financial anonymization
        verify(paymentRepository, times(1)).anonymizePaymentsByUserId(101L);
        verify(subscriptionRepository, times(1)).anonymizeSubscriptionsByUserId(101L);
        verify(logBackupAuditRepository, times(1)).disassociateUserFromAudits(101L);

        // 2. Native hard purge (must include previously soft-deleted records, bypass @SQLDelete)
        verify(userAvatarHistoryRepository, times(1)).hardDeleteAllByUserId(101L);
        verify(ttsHistoryRepository, times(1)).hardDeleteAllByUserId(101L);
        verify(liveSessionTurnRepository, times(1)).hardDeleteAllByUserId(101L);
        verify(speechToTextRequestRepository, times(1)).hardDeleteAllByUserId(101L);
        verify(otpVerificationRepository, times(1)).hardDeleteAllByUserIdOrEmail(101L, "testuser@speakit.com");
        verify(userRepository, times(1)).hardDeleteById(101L);
        verify(userRepository, never()).delete(any());

        // 3. Concurrent R2 deletion across current avatar + historical avatars + TTS & STT audio
        verify(avatarStorageService, times(1)).deleteAvatar(null, "https://r2.speakit.local/avatars/101.png");
        verify(avatarStorageService, times(1)).deleteAvatar("avatars/101_old.png", "https://r2.speakit.local/avatars/101_old.png");
        verify(audioStorageService, times(1)).deleteAudio("translate-audio/u_101/clip1.mp3", "https://r2.speakit.local/translate-audio/u_101/clip1.mp3");
        verify(audioStorageService, times(1)).deleteAudio("translate-audio/u_101/clip2.mp3", "https://r2.speakit.local/translate-audio/u_101/clip2.mp3");
        verify(audioStorageService, times(1)).deleteAudio("transcribe-audio/u_101/rec1.wav", "https://r2.speakit.local/transcribe-audio/u_101/rec1.wav");

        // 4. Session eviction
        verify(userSessionCacheService, times(1)).evictSession("testuser");

        // 5. Notifications & Alerts
        verify(emailService, times(1)).sendAccountDeletionEmail("testuser@speakit.com", "testuser");
        verify(discordService, times(1)).sendAccountDeletionAlert(eq("testuser"), eq(101L), eq("testuser@speakit.com"), any());
    }

    @Test
    @DisplayName("Cascading account deletion continues parallel R2 cleanup when one object delete fails")
    void testCascadingAccountDeletion_ToleratesSingleR2Failure() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("ValidPassword123!", "$2a$10$hashedPassword")).thenReturn(true);
        when(ttsHistoryRepository.findAllStorageObjectsIncludingDeletedByUserId(101L))
                .thenReturn(java.util.List.of(
                        storageObj("translate-audio/u_101/broken.mp3", null),
                        storageObj("translate-audio/u_101/healthy.mp3", null)
                ));
        doThrow(new RuntimeException("Simulated R2 timeout"))
                .when(audioStorageService).deleteAudio("translate-audio/u_101/broken.mp3", null);

        Map<String, String> response = accountMaintenanceService.deleteAccount(
                "testuser", DeleteAccountRequest.builder().password("ValidPassword123!").build());

        assertEquals("DELETED", response.get("status"));
        verify(audioStorageService, times(1)).deleteAudio("translate-audio/u_101/healthy.mp3", null);
        verify(userRepository, times(1)).hardDeleteById(101L);
    }

    @Test
    @DisplayName("Cascading account deletion succeeds with valid re-auth password")
    void testCascadingAccountDeletion_WithValidPassword() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("ValidPassword123!", "$2a$10$hashedPassword")).thenReturn(true);
        when(passwordEncoder.matches("ValidPassword123!", "$2a$10$hashedPassword")).thenReturn(true);

        DeleteAccountRequest request = DeleteAccountRequest.builder()
                .password("ValidPassword123!")
                .reason("No longer needed")
                .build();

        Map<String, String> response = accountMaintenanceService.deleteAccount("testuser", request);

        assertNotNull(response);
        assertEquals("DELETED", response.get("status"));
        verify(userRepository, times(1)).hardDeleteById(101L);
    }

    @Test
    @DisplayName("Cascading account deletion rejects invalid re-auth password with BadCredentialsException")
    void testCascadingAccountDeletion_WithInvalidPassword_ThrowsBadCredentials() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("WrongPassword", "$2a$10$hashedPassword")).thenReturn(false);

        DeleteAccountRequest request = DeleteAccountRequest.builder()
                .password("WrongPassword")
                .reason("Test")
                .build();

        assertThrows(BadCredentialsException.class, () -> accountMaintenanceService.deleteAccount("testuser", request));

        // Ensure nothing was deleted or anonymized
        verify(userRepository, never()).hardDeleteById(anyLong());
        verify(userRepository, never()).delete(any());
        verify(paymentRepository, never()).anonymizePaymentsByUserId(anyLong());
        verify(ttsHistoryRepository, never()).hardDeleteAllByUserId(anyLong());
        verifyNoInteractions(audioStorageService);
    }

    private StorageObjectProjection storageObj(String key, String url) {
        return new StorageObjectProjection() {
            @Override
            public String getStorageKey() {
                return key;
            }

            @Override
            public String getMediaUrl() {
                return url;
            }
        };
    }

    @Test
    @DisplayName("Cascading account deletion throws UsernameNotFoundException when user does not exist")
    void testCascadingAccountDeletion_UserNotFound() {
        when(userRepository.findByUsername("unknown")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> accountMaintenanceService.deleteAccount("unknown", null));
        verify(userRepository, never()).delete(any());
    }

    @Test
    @DisplayName("UserController DELETE /api/v1/users/me executes and returns 200 OK")
    void testUserController_DeleteAccount() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("ValidPassword123!", "$2a$10$hashedPassword")).thenReturn(true);

        Principal principal = () -> "testuser";
        ResponseEntity<Map<String, String>> response = userController.deleteAccount(
                DeleteAccountRequest.builder().password("ValidPassword123!").build(), principal);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("DELETED", response.getBody().get("status"));
    }

    @Test
    @DisplayName("Account deletion with null or blank password throws BadCredentialsException before any purge")
    void deleteAccount_nullOrBlankPassword_throwsBadCredentialsException() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));

        Principal principal = () -> "testuser";
        assertThrows(BadCredentialsException.class, () -> userController.deleteAccount(null, principal));
        assertThrows(BadCredentialsException.class, () -> accountMaintenanceService.deleteAccount(
                "testuser", DeleteAccountRequest.builder().password("   ").build()));

        verify(userRepository, never()).hardDeleteById(anyLong());
        verifyNoInteractions(paymentRepository, audioStorageService, avatarStorageService, emailService, discordService);
    }

    @Test
    @DisplayName("Account deletion defers R2, email, Discord, and cache cleanup until after commit and skips them on rollback")
    void deleteAccount_whenTransactionRollsBack_skipsExternalSideEffects() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("ValidPassword123!", "$2a$10$hashedPassword")).thenReturn(true);
        when(ttsHistoryRepository.findAllStorageObjectsIncludingDeletedByUserId(101L))
                .thenReturn(java.util.List.of(storageObj("translate-audio/u_101/clip.mp3", null)));
        doThrow(new RuntimeException("Simulated DB constraint failure"))
                .when(userRepository).hardDeleteById(101L);

        TransactionSynchronizationManager.initSynchronization();
        try {
            assertThrows(RuntimeException.class, () -> accountMaintenanceService.deleteAccount(
                    "testuser", DeleteAccountRequest.builder().password("ValidPassword123!").build()));

            verifyNoInteractions(audioStorageService, avatarStorageService, emailService, discordService, userSessionCacheService);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("Account deletion executes external R2, email, Discord, and cache cleanup only after commit")
    void deleteAccount_whenSynchronizationActive_executesExternalCleanupAfterCommit() {
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("ValidPassword123!", "$2a$10$hashedPassword")).thenReturn(true);
        when(ttsHistoryRepository.findAllStorageObjectsIncludingDeletedByUserId(101L))
                .thenReturn(java.util.List.of(storageObj("translate-audio/u_101/clip.mp3", null)));

        TransactionSynchronizationManager.initSynchronization();
        try {
            accountMaintenanceService.deleteAccount(
                    "testuser", DeleteAccountRequest.builder().password("ValidPassword123!").build());

            verifyNoInteractions(audioStorageService, avatarStorageService, emailService, discordService, userSessionCacheService);

            for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
                sync.afterCommit();
            }

            verify(audioStorageService, times(1)).deleteAudio("translate-audio/u_101/clip.mp3", null);
            verify(avatarStorageService, times(1)).deleteAvatar(null, "https://r2.speakit.local/avatars/101.png");
            verify(emailService, times(1)).sendAccountDeletionEmail("testuser@speakit.com", "testuser");
            verify(discordService, times(1)).sendAccountDeletionAlert(eq("testuser"), eq(101L), eq("testuser@speakit.com"), any());
            verify(userSessionCacheService, times(1)).evictSession("testuser");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
