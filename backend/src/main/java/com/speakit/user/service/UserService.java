package com.speakit.user.service;

import com.speakit.auth.dto.AuthResponse;
import com.speakit.auth.dto.VerifyEmailChangeRequest;
import com.speakit.auth.entity.OtpVerification;
import com.speakit.auth.repository.OtpVerificationRepository;
import com.speakit.billing.entity.PlanType;
import com.speakit.billing.service.SubscriptionService;
import com.speakit.config.WebSocketConfig;
import com.speakit.notification.service.OtpEmailSender;
import com.speakit.security.JwtService;
import com.speakit.shared.exception.BusinessException;
import com.speakit.shared.util.Sanitizer;
import com.speakit.stt.repository.SpeechToTextRequestRepository;
import com.speakit.tts.repository.TtsHistoryRepository;
import com.speakit.user.dto.AvatarResponse;
import com.speakit.user.dto.UpdateEmailRequest;
import com.speakit.user.dto.UpdateFullNameRequest;
import com.speakit.user.dto.UpdatePhoneRequest;
import com.speakit.user.dto.UpdateUsernameRequest;
import com.speakit.user.dto.UserProfileUpdateRequest;
import com.speakit.user.entity.User;
import com.speakit.user.entity.UserAvatarHistory;
import com.speakit.user.repository.UserAvatarHistoryRepository;
import com.speakit.user.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
@Slf4j
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final OtpVerificationRepository otpVerificationRepository;
    private final OtpEmailSender otpEmailSender;
    private final WebSocketConfig webSocketConfig;
    private final TtsHistoryRepository ttsHistoryRepository;
    private final SpeechToTextRequestRepository speechToTextRequestRepository;
    private final SubscriptionService subscriptionService;
    private final AvatarStorageService avatarStorageService;
    private final UserAvatarHistoryRepository userAvatarHistoryRepository;
    private final UserSessionCacheService userSessionCacheService;

    @Value("${auth.session-duration-ms:7200000}")
    private long sessionDurationMs = 7200000L;

    @Value("${auth.idle-timeout-ms:60000}")
    private long idleTimeoutMs = 60000L;

    @Value("${app.otp.expiry-minutes:10}")
    private int otpExpiryMinutes = 10;

    @Value("${avatar.daily-limit:2}")
    private int avatarDailyLimit = 2;

    @Autowired
    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            OtpVerificationRepository otpVerificationRepository,
            OtpEmailSender otpEmailSender,
            WebSocketConfig webSocketConfig,
            TtsHistoryRepository ttsHistoryRepository,
            SpeechToTextRequestRepository speechToTextRequestRepository,
            SubscriptionService subscriptionService,
            AvatarStorageService avatarStorageService,
            UserAvatarHistoryRepository userAvatarHistoryRepository,
            @Autowired(required = false) UserSessionCacheService userSessionCacheService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.otpVerificationRepository = otpVerificationRepository;
        this.otpEmailSender = otpEmailSender;
        this.webSocketConfig = webSocketConfig;
        this.ttsHistoryRepository = ttsHistoryRepository;
        this.speechToTextRequestRepository = speechToTextRequestRepository;
        this.subscriptionService = subscriptionService;
        this.avatarStorageService = avatarStorageService;
        this.userAvatarHistoryRepository = userAvatarHistoryRepository;
        this.userSessionCacheService = userSessionCacheService;
    }

    public void configureRuntimeSettings(long sessionDurationMs, long idleTimeoutMs, int otpExpiryMinutes, int avatarDailyLimit) {
        this.sessionDurationMs = sessionDurationMs;
        this.idleTimeoutMs = idleTimeoutMs;
        this.otpExpiryMinutes = otpExpiryMinutes;
        this.avatarDailyLimit = avatarDailyLimit;
    }

    public User getUserById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new BusinessException("User not found"));
    }

    public User getReferenceById(Long id) {
        return userRepository.getReferenceById(id);
    }

    public AuthResponse getUserProfile(String username) {
        var user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("User not found"));
        return buildAuthResponse(user, user.getSessionVersion());
    }

    @Transactional
    public void requestProfileUpdate(String currentUsername, String currentPassword) {
        var user = userRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (currentPassword != null && !currentPassword.isBlank()) {
            if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
                throw new BusinessException("Incorrect current password");
            }
        }

        String email = user.getEmail().toLowerCase().trim();
        otpVerificationRepository.invalidateExistingOtps(email, "PROFILE_UPDATE");

        String rawOtp = generateSecureOtp();
        String otpHash = hashOtp(rawOtp);

        OtpVerification verification = OtpVerification.builder()
                .user(user)
                .email(email)
                .otpHash(otpHash)
                .purpose("PROFILE_UPDATE")
                .expiresAt(LocalDateTime.now().plusMinutes(otpExpiryMinutes))
                .attemptsRemaining(5)
                .consumed(false)
                .build();
        otpVerificationRepository.save(verification);

        otpEmailSender.sendOtpEmail(email, user.getUsername(), rawOtp, otpExpiryMinutes);
        log.info("Profile update OTP generated and sent to current email: {}", maskEmail(email));
    }

    @Transactional
    public void requestProfileUpdate(String currentUsername) {
        requestProfileUpdate(currentUsername, null);
    }

    @Transactional
    public AuthResponse updateProfile(String currentUsername, UserProfileUpdateRequest request) {
        var user = userRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (request.getCurrentPassword() == null || !passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new BusinessException("Incorrect current password");
        }

        if (request.getOtp() == null || request.getOtp().isBlank()) {
            throw new BusinessException("OTP is required to update profile");
        }

        final String currentEmail = user.getEmail();
        var verification = otpVerificationRepository.findFirstByEmailIgnoreCaseAndPurposeAndConsumedFalseOrderByCreatedAtDesc(currentEmail, "PROFILE_UPDATE")
                .or(() -> otpVerificationRepository.findFirstByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc(currentEmail, "PROFILE_UPDATE"))
                .orElseThrow(() -> new BusinessException("No active profile update request found."));

        if (verification.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException("OTP has expired.");
        }

        if (verification.getAttemptsRemaining() <= 0) {
            throw new BusinessException("Maximum OTP attempts exceeded.");
        }

        String providedHash = hashOtp(request.getOtp());
        if (!verification.getOtpHash().equals(providedHash)) {
            verification.setAttemptsRemaining(verification.getAttemptsRemaining() - 1);
            otpVerificationRepository.save(verification);
            throw new BusinessException("Invalid OTP.");
        }

        verification.setConsumed(true);
        otpVerificationRepository.save(verification);

        boolean hasChanges = false;
        String previousUsername = null;

        if (request.getFullName() != null) {
            String sanitizedFullName = Sanitizer.sanitize(request.getFullName()).trim();
            String normalizedFullName = sanitizedFullName.isEmpty() ? null : sanitizedFullName;
            String existingFullName = user.getFullName() != null && !user.getFullName().trim().isEmpty()
                    ? user.getFullName().trim()
                    : null;
            if (!java.util.Objects.equals(normalizedFullName, existingFullName)) {
                user.setFullName(normalizedFullName);
                hasChanges = true;
            }
        }

        if (request.getUsername() != null && !request.getUsername().equalsIgnoreCase(user.getUsername())) {
            String sanitizedUsername = Sanitizer.sanitize(request.getUsername()).toLowerCase();
            if (userRepository.findByUsername(sanitizedUsername).isPresent()) {
                throw new BusinessException("Username already taken");
            }
            previousUsername = user.getUsername();
            user.setUsername(sanitizedUsername);
            bumpSessionVersion(user);
            hasChanges = true;
        }

        if (request.getPhoneNumber() != null) {
            String sanitizedPhone = request.getPhoneNumber().isBlank() ? null : Sanitizer.sanitize(request.getPhoneNumber()).trim();
            if (!java.util.Objects.equals(sanitizedPhone, user.getPhoneNumber())) {
                if (sanitizedPhone != null && userRepository.findByPhoneNumber(sanitizedPhone).isPresent()) {
                    throw new BusinessException("Phone number already taken");
                }
                user.setPhoneNumber(sanitizedPhone);
                hasChanges = true;
            }
        }

        if (request.getEmail() != null && !request.getEmail().equalsIgnoreCase(user.getEmail())) {
            String sanitizedEmail = Sanitizer.sanitize(request.getEmail()).toLowerCase();
            if (userRepository.findByEmail(sanitizedEmail).isPresent()) {
                throw new BusinessException("Email already taken");
            }
            user.setEmail(sanitizedEmail);
            user.setEmailVerified(true);
            hasChanges = true;
        }

        if (hasChanges) {
            user = userRepository.save(user);
            if (previousUsername != null) {
                evictAndNotifyUsernameChange(previousUsername, user.getUsername());
            }
        }

        return buildAuthResponse(user, user.getSessionVersion());
    }

    @Transactional
    public AuthResponse updateFullName(String username, UpdateFullNameRequest request) {
        var user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (request.getFullName() == null || request.getFullName().isBlank()) {
            throw new BusinessException("Full name is required");
        }

        String sanitizedFullName = Sanitizer.sanitize(request.getFullName()).trim();
        user.setFullName(sanitizedFullName);
        user = userRepository.save(user);
        log.info("Full name updated for user: {}", user.getUsername());
        return buildAuthResponse(user, user.getSessionVersion());
    }

    @Transactional
    public AuthResponse updateUsername(String currentUsername, UpdateUsernameRequest request) {
        var user = userRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (request.getUsername() == null || request.getUsername().isBlank()) {
            throw new BusinessException("Username is required");
        }

        String newUsername = Sanitizer.sanitize(request.getUsername()).toLowerCase().trim();
        if (!newUsername.equalsIgnoreCase(user.getUsername())) {
            if (userRepository.findByUsername(newUsername).isPresent()) {
                throw new BusinessException("Username already taken");
            }
            String previousUsername = user.getUsername();
            user.setUsername(newUsername);
            bumpSessionVersion(user);
            user = userRepository.save(user);
            evictAndNotifyUsernameChange(previousUsername, newUsername);
            log.info("Username updated from {} to {}", currentUsername, newUsername);
        }

        return buildAuthResponse(user, user.getSessionVersion());
    }

    private void bumpSessionVersion(User user) {
        long currentVersion = user.getSessionVersion() != null ? user.getSessionVersion() : 0L;
        user.setSessionVersion(currentVersion + 1);
    }

    private void evictAndNotifyUsernameChange(String previousUsername, String newUsername) {
        if (userSessionCacheService != null) {
            userSessionCacheService.evictSession(previousUsername);
            userSessionCacheService.evictSession(newUsername);
        }
        if (webSocketConfig != null && previousUsername != null) {
            webSocketConfig.notifyLogout(previousUsername);
        }
    }

    @Transactional
    public AuthResponse updatePhoneNumber(String username, UpdatePhoneRequest request) {
        var user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("User not found"));

        String rawPhone = request != null ? request.getPhoneNumber() : null;
        String sanitizedPhone = (rawPhone == null || rawPhone.isBlank()) ? null : Sanitizer.sanitize(rawPhone).trim();

        if (sanitizedPhone != null) {
            Optional<User> existing = userRepository.findByPhoneNumber(sanitizedPhone);
            if (existing.isPresent() && !existing.get().getId().equals(user.getId())) {
                throw new BusinessException("Phone number already taken");
            }
        }

        user.setPhoneNumber(sanitizedPhone);
        user = userRepository.save(user);
        log.info("Phone number updated for user: {}", user.getUsername());
        return buildAuthResponse(user, user.getSessionVersion());
    }

    @Transactional
    public void requestEmailChangeOtp(String username, String currentPassword) {
        var user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new BusinessException("Incorrect current password");
        }

        String email = user.getEmail().toLowerCase().trim();
        otpVerificationRepository.invalidateExistingOtps(email, "EMAIL_CHANGE");

        String rawOtp = generateSecureOtp();
        String otpHash = hashOtp(rawOtp);
        OtpVerification verification = OtpVerification.builder()
                .user(user)
                .email(email)
                .otpHash(otpHash)
                .purpose("EMAIL_CHANGE")
                .expiresAt(LocalDateTime.now().plusMinutes(otpExpiryMinutes))
                .attemptsRemaining(5)
                .consumed(false)
                .build();
        otpVerificationRepository.save(verification);

        otpEmailSender.sendOtpEmail(email, user.getUsername(), rawOtp, otpExpiryMinutes);
        log.info("Email change OTP generated for user: {}", user.getUsername());
    }

    @Transactional
    public AuthResponse updateEmail(String username, UpdateEmailRequest request) {
        var user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (request.getCurrentPassword() == null || !passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new BusinessException("Incorrect current password");
        }

        if (request.getOtp() == null || request.getOtp().isBlank()) {
            throw new BusinessException("OTP is required to update email");
        }

        String currentEmail = user.getEmail().toLowerCase().trim();
        OtpVerification verification = otpVerificationRepository
                .findFirstByEmailIgnoreCaseAndPurposeAndConsumedFalseOrderByCreatedAtDesc(currentEmail, "EMAIL_CHANGE")
                .or(() -> otpVerificationRepository.findFirstByEmailIgnoreCaseAndPurposeAndConsumedFalseOrderByCreatedAtDesc(currentEmail, "PROFILE_UPDATE"))
                .or(() -> otpVerificationRepository.findFirstByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc(currentEmail, "EMAIL_CHANGE"))
                .orElseThrow(() -> new BusinessException("No active email update verification code found. Please request a new code."));

        if (verification.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException("Verification code has expired. Please request a new one.");
        }

        if (verification.getAttemptsRemaining() <= 0) {
            throw new BusinessException("Maximum attempts exceeded. Please request a new code.");
        }

        String providedHash = hashOtp(request.getOtp());
        if (!verification.getOtpHash().equals(providedHash)) {
            verification.setAttemptsRemaining(verification.getAttemptsRemaining() - 1);
            otpVerificationRepository.save(verification);
            throw new BusinessException("Invalid verification code. Attempts remaining: " + verification.getAttemptsRemaining());
        }

        verification.setConsumed(true);
        otpVerificationRepository.save(verification);

        String newEmail = Sanitizer.sanitize(request.getNewEmail()).toLowerCase().trim();
        if (!newEmail.equalsIgnoreCase(user.getEmail())) {
            if (userRepository.findByEmail(newEmail).isPresent()) {
                throw new BusinessException("Email already taken");
            }
            user.setEmail(newEmail);
            user.setEmailVerified(true);
            user = userRepository.save(user);
            log.info("Email updated for user {}: {}", user.getUsername(), maskEmail(newEmail));
        }

        return buildAuthResponse(user, user.getSessionVersion());
    }

    @Transactional
    public AuthResponse verifyEmailChange(String username, VerifyEmailChangeRequest request) {
        var user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("User not found"));
        return buildAuthResponse(user, user.getSessionVersion());
    }

    @Transactional
    public AuthResponse cancelProfileChanges(String username) {
        var user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("User not found"));
        otpVerificationRepository.invalidateExistingOtps(user.getEmail(), "PROFILE_UPDATE");
        return buildAuthResponse(user, user.getSessionVersion());
    }

    @Transactional
    public void resendProfileOtp(String username) {
        requestProfileUpdate(username);
    }

    @Transactional
    public AvatarResponse updateAvatar(String username, MultipartFile file) throws IOException {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("User not found"));

        LocalDateTime startOfTodayUtc = LocalDate.now(ZoneOffset.UTC).atStartOfDay();
        long currentChangesToday = userAvatarHistoryRepository.countByUserIdAndActionAndCreatedAtGreaterThanEqual(
                user.getId(),
                "UPLOAD",
                startOfTodayUtc
        );

        if (avatarDailyLimit > 0 && currentChangesToday >= avatarDailyLimit) {
            throw new IllegalArgumentException(String.format(
                    "Daily avatar change limit reached. You can only change your profile picture %d times per day. Resets at 00:00 UTC.",
                    avatarDailyLimit
            ));
        }

        AvatarStorageService.StoredAvatar stored = avatarStorageService.storeAvatar(user.getId(), file);

        user.setAvatarStorageKey(stored.avatarStorageKey());
        userRepository.save(user);

        UserAvatarHistory history = UserAvatarHistory.builder()
                .user(user)
                .avatarStorageKey(stored.avatarStorageKey())
                .action("UPLOAD")
                .fileSizeBytes(stored.fileSizeBytes())
                .mimeType(stored.mimeType())
                .build();
        userAvatarHistoryRepository.save(history);

        int remainingToday = (int) Math.max(0, avatarDailyLimit - (currentChangesToday + 1));

        return AvatarResponse.builder()
                .avatarStorageKey(resolveClientAvatarUrl(user))
                .action("UPLOAD")
                .dailyLimit(avatarDailyLimit)
                .remainingChangesToday(remainingToday)
                .updatedAt(LocalDateTime.now(ZoneOffset.UTC))
                .build();
    }

    public record AvatarStreamResult(java.io.InputStream stream, String contentType) {}

    public AvatarStreamResult openMyAvatarStream(String username) throws IOException {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("User not found"));
        if (user.getAvatarStorageKey() == null || user.getAvatarStorageKey().isBlank()) {
            return null;
        }
        java.io.InputStream stream = avatarStorageService.getAvatarInputStream(null, user.getAvatarStorageKey());
        if (stream == null) {
            return null;
        }
        return new AvatarStreamResult(stream, avatarStorageService.resolveMediaType(null, user.getAvatarStorageKey()));
    }

    private String resolveClientAvatarUrl(User user) {
        String raw = user.getAvatarStorageKey();
        if (raw == null || raw.isBlank()) {
            return null;
        }
        boolean isManagedAvatar = raw.startsWith("avatars/")
                || raw.contains("/avatars/")
                || raw.contains("r2.cloudflarestorage.com")
                || raw.contains("cdn-speakit-avatar")
                || raw.startsWith("/uploads/");
        if (!isManagedAvatar) {
            return raw;
        }
        return "/api/v1/users/me/avatar?v=" + Math.abs(raw.hashCode());
    }

    @Transactional
    public AvatarResponse deleteAvatar(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("User not found"));

        String oldAvatarUrl = user.getAvatarStorageKey();
        if (oldAvatarUrl != null) {
            user.setAvatarStorageKey(null);
            userRepository.save(user);
        }

        UserAvatarHistory history = UserAvatarHistory.builder()
                .user(user)
                .avatarStorageKey(null)
                .action("DELETE")
                .fileSizeBytes(0L)
                .mimeType(null)
                .build();
        userAvatarHistoryRepository.save(history);

        LocalDateTime startOfTodayUtc = LocalDate.now(ZoneOffset.UTC).atStartOfDay();
        long uploadsToday = userAvatarHistoryRepository.countByUserIdAndActionAndCreatedAtGreaterThanEqual(
                user.getId(),
                "UPLOAD",
                startOfTodayUtc
        );
        int remainingToday = (int) Math.max(0, avatarDailyLimit - uploadsToday);

        return AvatarResponse.builder()
                .avatarStorageKey(null)
                .action("DELETE")
                .dailyLimit(avatarDailyLimit)
                .remainingChangesToday(remainingToday)
                .updatedAt(LocalDateTime.now(ZoneOffset.UTC))
                .build();
    }

    public AuthResponse buildAuthResponse(User user, Long sessionVersion) {
        String role = user.getRole();
        String roleName = role.startsWith("ROLE_") ? role.substring(5) : role;
        UserDetails userDetails = org.springframework.security.core.userdetails.User.builder()
                .username(user.getUsername())
                .password(user.getPassword() != null ? user.getPassword() : "")
                .roles(roleName)
                .build();

        Long effectiveSessionVersion = (sessionVersion != null) ? sessionVersion : 1L;
        Map<String, Object> claims = new HashMap<>();
        claims.put("sessionVersion", effectiveSessionVersion);
        String token = jwtService.generateToken(claims, userDetails);

        Integer dailyCount = null;
        Integer dailyLimit = null;
        Integer charactersUsed = null;
        Integer characterLimit = null;
        int avatarChangesToday = 0;

        if (user.getId() != null && ttsHistoryRepository != null && subscriptionService != null) {
            try {
                long t0 = System.currentTimeMillis();
                dailyLimit = subscriptionService.getDailySynthesisLimit(user.getPlanType(), user.getSubscriptionStatus(), user.getPlanExpiry());
                PlanType effectivePlan = subscriptionService.hasActivePremiumAccess(user.getPlanType(), user.getSubscriptionStatus(), user.getPlanExpiry())
                        ? user.getPlanType()
                        : PlanType.FREE;
                characterLimit = subscriptionService.getMonthlyCharacterLimit(effectivePlan);
                long tLimits = System.currentTimeMillis() - t0;

                LocalDate todayUtc = LocalDate.now(ZoneOffset.UTC);
                LocalDateTime todayStart = todayUtc.atStartOfDay();
                LocalDateTime monthStart = todayUtc.withDayOfMonth(1).atStartOfDay();
                LocalDateTime startOfTodayUtc = todayStart;
                final Long finalUserId = user.getId();

                long tDb0 = System.currentTimeMillis();
                dailyCount = (int) ttsHistoryRepository.countRecentByUserId(finalUserId, todayStart);

                Optional<Long> activeLedgerChars = UserRepository.findCurrentMonthUsageCharsIfActive(userRepository, finalUserId);
                if (activeLedgerChars.isPresent()) {
                    charactersUsed = activeLedgerChars.get().intValue();
                } else {
                    long ttsChars = ttsHistoryRepository.sumCharactersUsedSince(finalUserId, monthStart);
                    long sttChars = speechToTextRequestRepository != null ? speechToTextRequestRepository.sumCharactersUsedSince(finalUserId, monthStart) : 0L;
                    charactersUsed = (int) (ttsChars + sttChars);
                }

                if (userAvatarHistoryRepository != null) {
                    avatarChangesToday = (int) userAvatarHistoryRepository.countByUserIdAndActionAndCreatedAtGreaterThanEqual(
                            finalUserId, "UPLOAD", startOfTodayUtc);
                }

                log.info("Auth stats timing: limits={}ms, sequentialDbQueries={}ms",
                        tLimits, (System.currentTimeMillis() - tDb0));
            } catch (Exception e) {
                log.warn("Failed to compute user usage stats for auth response", e);
            }
        }

        return AuthResponse.builder()
                .token(token)
                .username(user.getUsername())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phoneNumber(user.getPhoneNumber())
                .avatarStorageKey(resolveClientAvatarUrl(user))
                .role(user.getRole())
                .planType(user.getPlanType().name())
                .subscriptionStatus(user.getSubscriptionStatus() != null ? user.getSubscriptionStatus().name() : "ACTIVE")
                .planExpiry(user.getPlanExpiry())
                .sessionVersion(sessionVersion)
                .sessionDurationMs(sessionDurationMs)
                .idleTimeoutMs(idleTimeoutMs)
                .emailVerified(user.isEmailVerified())
                .characterLimit(characterLimit)
                .charactersUsed(charactersUsed)
                .dailyCount(dailyCount)
                .dailyLimit(dailyLimit)
                .avatarDailyLimit(avatarDailyLimit)
                .avatarChangeCount(avatarChangesToday)
                .build();
    }

    public static String generateSecureOtp() {
        SecureRandom random = new SecureRandom();
        int otp = 100000 + random.nextInt(900000);
        return String.valueOf(otp);
    }

    public static String hashOtp(String otp) {
        if (otp == null) {
            return "";
        }
        String cleanOtp = otp.trim().replaceAll("[^0-9]", "");
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(cleanOtp.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("Failed to hash OTP", e);
        }
    }

    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        String[] parts = email.split("@");
        String local = parts[0];
        String domain = parts[1];
        if (local.length() <= 2) {
            return "***@" + domain;
        }
        return local.substring(0, 2) + "****" + domain;
    }
}
