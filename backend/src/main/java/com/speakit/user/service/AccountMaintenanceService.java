package com.speakit.user.service;

import com.speakit.auth.repository.OtpVerificationRepository;
import com.speakit.auth.repository.PendingRegistrationRepository;
import com.speakit.billing.repository.PaymentRepository;
import com.speakit.billing.repository.SubscriptionRepository;
import com.speakit.notification.repository.LogBackupAuditRepository;
import com.speakit.notification.service.DiscordService;
import com.speakit.notification.service.EmailService;
import com.speakit.shared.repository.StorageObjectProjection;
import com.speakit.stt.repository.LiveSessionTurnRepository;
import com.speakit.stt.repository.SpeechToTextRequestRepository;
import com.speakit.tts.repository.TtsHistoryRepository;
import com.speakit.tts.service.AudioStorageService;
import com.speakit.user.dto.DeleteAccountRequest;
import com.speakit.user.entity.User;
import com.speakit.user.repository.UserAvatarHistoryRepository;
import com.speakit.user.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;

/**
 * Handles DPDP Act / App Store permanent account deletion and periodic staging cleanup.
 */
@Service
@Slf4j
public class AccountMaintenanceService {

    private static final int ACCOUNT_DELETE_R2_CONCURRENCY = 16;

    private final UserRepository userRepository;
    private final PendingRegistrationRepository pendingRegistrationRepository;
    private final PasswordEncoder passwordEncoder;
    private final OtpVerificationRepository otpVerificationRepository;
    private final TtsHistoryRepository ttsHistoryRepository;
    private final SpeechToTextRequestRepository speechToTextRequestRepository;
    private final UserAvatarHistoryRepository userAvatarHistoryRepository;
    private final LiveSessionTurnRepository liveSessionTurnRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final PaymentRepository paymentRepository;
    private final LogBackupAuditRepository logBackupAuditRepository;
    private final UserSessionCacheService userSessionCacheService;
    private final AvatarStorageService avatarStorageService;
    private final AudioStorageService audioStorageService;
    private final EmailService emailService;
    private final DiscordService discordService;

    @Autowired
    public AccountMaintenanceService(
            UserRepository userRepository,
            PendingRegistrationRepository pendingRegistrationRepository,
            PasswordEncoder passwordEncoder,
            OtpVerificationRepository otpVerificationRepository,
            TtsHistoryRepository ttsHistoryRepository,
            SpeechToTextRequestRepository speechToTextRequestRepository,
            UserAvatarHistoryRepository userAvatarHistoryRepository,
            @Autowired(required = false) LiveSessionTurnRepository liveSessionTurnRepository,
            @Autowired(required = false) SubscriptionRepository subscriptionRepository,
            @Autowired(required = false) PaymentRepository paymentRepository,
            @Autowired(required = false) LogBackupAuditRepository logBackupAuditRepository,
            @Autowired(required = false) UserSessionCacheService userSessionCacheService,
            @Autowired(required = false) AvatarStorageService avatarStorageService,
            @Autowired(required = false) AudioStorageService audioStorageService,
            @Autowired(required = false) EmailService emailService,
            @Autowired(required = false) DiscordService discordService
    ) {
        this.userRepository = userRepository;
        this.pendingRegistrationRepository = pendingRegistrationRepository;
        this.passwordEncoder = passwordEncoder;
        this.otpVerificationRepository = otpVerificationRepository;
        this.ttsHistoryRepository = ttsHistoryRepository;
        this.speechToTextRequestRepository = speechToTextRequestRepository;
        this.userAvatarHistoryRepository = userAvatarHistoryRepository;
        this.liveSessionTurnRepository = liveSessionTurnRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.paymentRepository = paymentRepository;
        this.logBackupAuditRepository = logBackupAuditRepository;
        this.userSessionCacheService = userSessionCacheService;
        this.avatarStorageService = avatarStorageService;
        this.audioStorageService = audioStorageService;
        this.emailService = emailService;
        this.discordService = discordService;
    }

    /**
     * Permanent User Account Deletion & Cascading Purge per DPDP Act 2023 & Apple Guideline 5.1.1(v).
     */
    @Transactional
    public Map<String, String> deleteAccount(String username, DeleteAccountRequest request) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username is required for account deletion");
        }

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));

        if (request == null || request.getPassword() == null || request.getPassword().isBlank()) {
            log.warn("Account deletion failed: missing password confirmation for user: {}", username);
            throw new BadCredentialsException("Password confirmation is required");
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            log.warn("Account deletion failed: invalid password confirmation for user: {}", username);
            throw new BadCredentialsException("Invalid password confirmation");
        }

        Long userId = user.getId();
        String email = user.getEmail();
        String reason = (request.getReason() != null) ? request.getReason() : "In-App Self Service";

        log.info("ACCOUNT_DELETION_AUDIT: Initiating cascading purge for userId={}, username={}, email={}, reason='{}' in compliance with DPDP Act 2023 and Apple Guideline 5.1.1(v)",
                userId, username, email, reason);

        List<Runnable> storageDeleteTasks = collectAccountStorageDeleteTasks(userId, user.getAvatarStorageKey());

        if (paymentRepository != null) {
            paymentRepository.anonymizePaymentsByUserId(userId);
        }
        if (subscriptionRepository != null) {
            subscriptionRepository.anonymizeSubscriptionsByUserId(userId);
        }
        if (logBackupAuditRepository != null) {
            logBackupAuditRepository.disassociateUserFromAudits(userId);
        }

        userAvatarHistoryRepository.hardDeleteAllByUserId(userId);
        ttsHistoryRepository.hardDeleteAllByUserId(userId);
        if (liveSessionTurnRepository != null) {
            liveSessionTurnRepository.hardDeleteAllByUserId(userId);
        }
        speechToTextRequestRepository.hardDeleteAllByUserId(userId);
        otpVerificationRepository.hardDeleteAllByUserIdOrEmail(userId, email);
        pendingRegistrationRepository.hardDeleteAllByEmailOrUsername(email, username);

        userRepository.hardDeleteById(userId);

        runAfterCommit(() -> {
            dispatchDeletionNotifications(username, userId, email, reason);
            executeAccountExternalCleanupConcurrently(username, storageDeleteTasks);
        });

        log.info("ACCOUNT_DELETION_AUDIT: Successfully completed cascading purge for userId={}, username={}", userId, username);

        return Map.of(
                "message", "Account and associated personal data successfully deleted in compliance with DPDP Act and App Store guidelines.",
                "status", "DELETED"
        );
    }

    private record StorageTarget(String storageKey, String mediaUrl) {}

    private List<Runnable> collectAccountStorageDeleteTasks(Long userId, String currentAvatarUrl) {
        List<Runnable> tasks = new ArrayList<>();

        if (avatarStorageService != null) {
            Set<StorageTarget> avatarTargets = new LinkedHashSet<>();
            if (currentAvatarUrl != null && !currentAvatarUrl.isBlank()) {
                avatarTargets.add(new StorageTarget(null, currentAvatarUrl));
            }
            for (StorageObjectProjection obj : safeList(userAvatarHistoryRepository.findAllStorageObjectsIncludingDeletedByUserId(userId))) {
                addStorageTargetIfPresent(avatarTargets, obj);
            }
            for (StorageTarget target : avatarTargets) {
                tasks.add(() -> avatarStorageService.deleteAvatar(target.storageKey(), target.mediaUrl()));
            }
        }

        if (audioStorageService != null) {
            Set<StorageTarget> audioTargets = new LinkedHashSet<>();
            for (StorageObjectProjection obj : safeList(ttsHistoryRepository.findAllStorageObjectsIncludingDeletedByUserId(userId))) {
                addStorageTargetIfPresent(audioTargets, obj);
            }
            for (StorageObjectProjection obj : safeList(speechToTextRequestRepository.findAllStorageObjectsIncludingDeletedByUserId(userId))) {
                addStorageTargetIfPresent(audioTargets, obj);
            }
            for (StorageTarget target : audioTargets) {
                tasks.add(() -> audioStorageService.deleteAudio(target.storageKey(), target.mediaUrl()));
            }
        }

        return tasks;
    }

    private void addStorageTargetIfPresent(Set<StorageTarget> targets, StorageObjectProjection obj) {
        if (obj == null) {
            return;
        }
        String key = (obj.getStorageKey() != null && !obj.getStorageKey().isBlank()) ? obj.getStorageKey() : null;
        String url = (obj.getMediaUrl() != null && !obj.getMediaUrl().isBlank()) ? obj.getMediaUrl() : null;
        if (key != null || url != null) {
            targets.add(new StorageTarget(key, url));
        }
    }

    private <T> List<T> safeList(List<T> items) {
        return (items != null) ? items : List.of();
    }

    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    private void dispatchDeletionNotifications(String username, Long userId, String email, String reason) {
        if (discordService != null) {
            try {
                discordService.sendAccountDeletionAlert(username, userId, email, reason);
            } catch (Exception e) {
                log.warn("Failed to dispatch Discord account deletion alert: {}", e.getMessage());
            }
        }

        if (emailService != null && email != null) {
            try {
                emailService.sendAccountDeletionEmail(email, username);
            } catch (Exception e) {
                log.warn("Failed to dispatch account deletion email: {}", e.getMessage());
            }
        }
    }

    private void executeAccountExternalCleanupConcurrently(String username, List<Runnable> storageDeleteTasks) {
        List<Runnable> allTasks = new ArrayList<>(storageDeleteTasks.size() + 1);
        allTasks.addAll(storageDeleteTasks);
        if (userSessionCacheService != null) {
            allTasks.add(() -> userSessionCacheService.evictSession(username));
        }
        if (allTasks.isEmpty()) {
            return;
        }

        Semaphore limiter = new Semaphore(ACCOUNT_DELETE_R2_CONCURRENCY);
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<CompletableFuture<Void>> futures = allTasks.stream()
                    .map(task -> CompletableFuture.runAsync(() -> {
                        boolean acquired = false;
                        try {
                            limiter.acquire();
                            acquired = true;
                            task.run();
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            log.warn("Interrupted during external account cleanup for user={}", username);
                        } catch (Exception e) {
                            log.warn("External object cleanup task failed during account deletion for user={}: {}", username, e.getMessage());
                        } finally {
                            if (acquired) {
                                limiter.release();
                            }
                        }
                    }, executor))
                    .toList();

            CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
        }
    }

    /**
     * Periodic maintenance task to expire abandoned staging registrations
     * and soft-delete stale staging audit records older than 30 days.
     */
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void purgeStaleUnverifiedAccounts() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime purgeCutoff = now.minusDays(30);
        OffsetDateTime softDeletedAt = OffsetDateTime.now(ZoneOffset.UTC);
        try {
            int expiredCount = pendingRegistrationRepository.expireStaleRegistrations(now);
            int softDeletedPending = pendingRegistrationRepository.softDeleteExpiredRegistrationsOlderThan(purgeCutoff, softDeletedAt);
            int softDeletedOtps = otpVerificationRepository.softDeleteExpiredOtps(now, softDeletedAt);

            if (expiredCount > 0 || softDeletedPending > 0 || softDeletedOtps > 0) {
                log.info("Staging maintenance: expired {} pending registrations, soft-deleted {} stale records (>30d), soft-deleted {} expired OTPs",
                        expiredCount, softDeletedPending, softDeletedOtps);
            }
        } catch (Exception e) {
            log.error("Failed to run staging registrations maintenance: {}", e.getMessage(), e);
        }
    }
}
