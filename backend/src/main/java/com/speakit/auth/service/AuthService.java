package com.speakit.auth.service;

import com.speakit.auth.dto.AuthRequest;
import com.speakit.auth.dto.AuthResponse;
import com.speakit.auth.dto.ChangePasswordRequest;
import com.speakit.auth.dto.ForgotPasswordRequest;
import com.speakit.auth.dto.ResendOtpRequest;
import com.speakit.auth.dto.ResetPasswordRequest;
import com.speakit.auth.dto.VerifyEmailRequest;
import com.speakit.auth.entity.OtpVerification;
import com.speakit.auth.entity.PendingRegistration;
import com.speakit.auth.repository.OtpVerificationRepository;
import com.speakit.auth.repository.PendingRegistrationRepository;
import com.speakit.billing.entity.PlanType;
import com.speakit.config.WebSocketConfig;
import com.speakit.notification.service.OtpEmailSender;
import com.speakit.shared.exception.BusinessException;
import com.speakit.shared.util.Sanitizer;
import com.speakit.tts.service.WSTicketService;
import com.speakit.user.entity.User;
import com.speakit.user.repository.UserRepository;
import com.speakit.user.service.UserService;
import com.speakit.user.service.UserSessionCacheService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final PendingRegistrationRepository pendingRegistrationRepository;
    private final PasswordEncoder passwordEncoder;
    private final OtpVerificationRepository otpVerificationRepository;
    private final OtpEmailSender otpEmailSender;
    private final WSTicketService wsTicketService;
    private final WebSocketConfig webSocketConfig;
    private final UserSessionCacheService userSessionCacheService;
    private final UserService userService;

    @Value("${auth.session-duration-ms:7200000}")
    private long sessionDurationMs = 7200000L;

    @Value("${auth.idle-timeout-ms:60000}")
    private long idleTimeoutMs = 60000L;

    @Value("${app.otp.expiry-minutes:10}")
    private int otpExpiryMinutes = 10;

    @Value("${avatar.daily-limit:2}")
    private int avatarDailyLimit = 2;

    @Autowired
    public AuthService(
            UserRepository userRepository,
            PendingRegistrationRepository pendingRegistrationRepository,
            PasswordEncoder passwordEncoder,
            OtpVerificationRepository otpVerificationRepository,
            OtpEmailSender otpEmailSender,
            WSTicketService wsTicketService,
            WebSocketConfig webSocketConfig,
            @Autowired(required = false) UserSessionCacheService userSessionCacheService,
            UserService userService
    ) {
        this.userRepository = userRepository;
        this.pendingRegistrationRepository = pendingRegistrationRepository;
        this.passwordEncoder = passwordEncoder;
        this.otpVerificationRepository = otpVerificationRepository;
        this.otpEmailSender = otpEmailSender;
        this.wsTicketService = wsTicketService;
        this.webSocketConfig = webSocketConfig;
        this.userSessionCacheService = userSessionCacheService;
        this.userService = userService;
    }

    @Transactional
    public AuthResponse register(AuthRequest request) {
        String sanitizedUsername = Sanitizer.sanitize(request.getUsername()).toLowerCase().trim();
        String sanitizedEmail = Sanitizer.sanitize(request.getEmail()).toLowerCase().trim();
        String sanitizedPhone = (request.getPhoneNumber() != null && !request.getPhoneNumber().isBlank())
                ? Sanitizer.sanitize(request.getPhoneNumber()).trim()
                : null;
        String sanitizedFullName = (request.getFullName() != null && !request.getFullName().isBlank())
                ? Sanitizer.sanitize(request.getFullName()).trim()
                : null;

        if (userRepository.findByEmail(sanitizedEmail).isPresent()) {
            throw new BusinessException("Email already taken");
        }
        if (userRepository.findByUsername(sanitizedUsername).isPresent()) {
            throw new BusinessException("Username already taken");
        }
        if (sanitizedPhone != null && userRepository.findByPhoneNumber(sanitizedPhone).isPresent()) {
            throw new BusinessException("Phone number already taken");
        }

        var pendingByUsername = pendingRegistrationRepository.findFirstByUsernameIgnoreCaseAndStatusOrderByCreatedAtDesc(sanitizedUsername, "PENDING");
        if (pendingByUsername.isPresent() && !pendingByUsername.get().getEmail().equalsIgnoreCase(sanitizedEmail)) {
            if (pendingByUsername.get().getExpiresAt().isAfter(LocalDateTime.now())) {
                throw new BusinessException("Username already taken");
            }
        }

        pendingRegistrationRepository.expireActiveRegistrationsForEmail(sanitizedEmail);

        String rawOtp = UserService.generateSecureOtp();
        String otpHash = UserService.hashOtp(rawOtp);

        PendingRegistration pendingRegistration = PendingRegistration.builder()
                .username(sanitizedUsername)
                .fullName(sanitizedFullName)
                .email(sanitizedEmail)
                .phoneNumber(sanitizedPhone)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .otpHash(otpHash)
                .attemptsRemaining(5)
                .status("PENDING")
                .expiresAt(LocalDateTime.now().plusMinutes(otpExpiryMinutes))
                .build();
        pendingRegistrationRepository.save(pendingRegistration);

        otpEmailSender.sendOtpEmail(sanitizedEmail, sanitizedUsername, rawOtp, otpExpiryMinutes);

        log.info("New registration staged in pending_registrations for email: {}", UserService.maskEmail(sanitizedEmail));

        return AuthResponse.builder()
                .username(sanitizedUsername)
                .fullName(sanitizedFullName)
                .email(sanitizedEmail)
                .phoneNumber(sanitizedPhone)
                .role("ROLE_USER")
                .planType(PlanType.FREE.name())
                .subscriptionStatus("ACTIVE")
                .emailVerified(false)
                .avatarDailyLimit(avatarDailyLimit)
                .avatarChangeCount(0)
                .build();
    }

    public AuthResponse login(AuthRequest request) {
        String rawIdentifier = Sanitizer.sanitize(request.getUsername()).trim();
        String sanitizedIdentifier = rawIdentifier.toLowerCase();
        String digitsOnly = rawIdentifier.replaceAll("[^0-9]", "");

        var user = userRepository.findByUsername(sanitizedIdentifier)
                .or(() -> userRepository.findByEmail(sanitizedIdentifier))
                .or(() -> userRepository.findByPhoneNumber(rawIdentifier))
                .or(() -> {
                    if (digitsOnly.length() >= 7 && digitsOnly.length() <= 15) {
                        return userRepository.findByPhoneNumber("+" + digitsOnly)
                                .or(() -> userRepository.findByPhoneNumber(digitsOnly))
                                .or(() -> userRepository.findByPhoneNumberSuffix(digitsOnly));
                    }
                    return Optional.empty();
                })
                .orElseThrow(() -> new BadCredentialsException("Bad credentials"));

        if (!user.isActive()) {
            throw new BusinessException("Account is deactivated. Please contact support.");
        }

        if (!"ACTIVE".equals(user.getAccountStatus()) || !user.isEmailVerified()) {
            throw new BusinessException("EMAIL_NOT_VERIFIED:" + user.getEmail());
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BadCredentialsException("Bad credentials");
        }

        if (user.getSessionVersion() == null) {
            user.setSessionVersion(1L);
            user = userRepository.save(user);
        }

        if (userSessionCacheService != null) {
            userSessionCacheService.evictSession(user.getUsername());
        }

        log.info("User {} logged in successfully", user.getUsername());
        return userService.buildAuthResponse(user, user.getSessionVersion());
    }

    public void logout(String username) {
        userRepository.incrementSessionVersion(username);
        if (userSessionCacheService != null) {
            userSessionCacheService.evictSession(username);
        }
        webSocketConfig.notifyLogout(username);
        log.info("User {} logged out, session invalidated", username);
    }

    public String issueWSTicket(String username) {
        return wsTicketService.createTicket(username);
    }

    public boolean isUsernameTaken(String username) {
        String sanitized = Sanitizer.sanitize(username).toLowerCase().trim();
        if (userRepository.findByUsername(sanitized).isPresent()) {
            return true;
        }
        return pendingRegistrationRepository
                .findFirstByUsernameIgnoreCaseAndStatusOrderByCreatedAtDesc(sanitized, "PENDING")
                .filter(p -> p.getExpiresAt().isAfter(LocalDateTime.now()))
                .isPresent();
    }

    public boolean isEmailTaken(String email) {
        String sanitized = Sanitizer.sanitize(email).toLowerCase().trim();
        return userRepository.findByEmail(sanitized).isPresent();
    }

    public boolean isPhoneTaken(String phone) {
        if (phone == null || phone.isBlank()) {
            return false;
        }
        String sanitized = Sanitizer.sanitize(phone).trim();
        return userRepository.findByPhoneNumber(sanitized).isPresent();
    }

    @Transactional
    public AuthResponse verifyEmail(VerifyEmailRequest request) {
        String sanitizedEmail = Sanitizer.sanitize(request.getEmail()).toLowerCase().trim();

        var pendingOpt = pendingRegistrationRepository
                .findFirstByEmailIgnoreCaseAndStatusOrderByCreatedAtDesc(sanitizedEmail, "PENDING");

        if (pendingOpt.isPresent()) {
            PendingRegistration pending = pendingOpt.get();

            if (pending.getExpiresAt().isBefore(LocalDateTime.now())) {
                pending.setStatus("EXPIRED");
                pendingRegistrationRepository.save(pending);
                throw new BusinessException("Verification code has expired. Please request a new one.");
            }

            if (pending.getAttemptsRemaining() <= 0) {
                pending.setStatus("EXPIRED");
                pendingRegistrationRepository.save(pending);
                throw new BusinessException("Maximum attempts exceeded. Please request a new code.");
            }

            String providedHash = UserService.hashOtp(request.getOtp());
            if (!pending.getOtpHash().equals(providedHash)) {
                pending.setAttemptsRemaining(pending.getAttemptsRemaining() - 1);
                pendingRegistrationRepository.save(pending);
                throw new BusinessException("Invalid verification code. Attempts remaining: " + pending.getAttemptsRemaining());
            }

            pending.setStatus("VERIFIED");
            pendingRegistrationRepository.save(pending);

            if (userRepository.findByEmail(pending.getEmail()).isPresent()) {
                throw new BusinessException("Email already taken");
            }
            if (userRepository.findByUsername(pending.getUsername()).isPresent()) {
                throw new BusinessException("Username already taken");
            }

            User newUser = User.builder()
                    .username(pending.getUsername())
                    .fullName(pending.getFullName())
                    .email(pending.getEmail())
                    .phoneNumber(pending.getPhoneNumber())
                    .password(pending.getPasswordHash())
                    .role("ROLE_USER")
                    .planType(PlanType.FREE)
                    .emailVerified(true)
                    .accountStatus("ACTIVE")
                    .consentAccepted(true)
                    .consentTimestamp(LocalDateTime.now())
                    .build();
            newUser = userRepository.save(newUser);

            log.info("User {} verified and promoted from staging to users table", newUser.getUsername());
            return userService.buildAuthResponse(newUser, newUser.getSessionVersion());
        }

        OtpVerification verification = otpVerificationRepository
                .findFirstByEmailIgnoreCaseAndPurposeAndConsumedFalseOrderByCreatedAtDesc(sanitizedEmail, "SIGNUP_VERIFICATION")
                .or(() -> otpVerificationRepository.findFirstByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc(sanitizedEmail, "SIGNUP_VERIFICATION"))
                .orElseThrow(() -> {
                    log.warn("No active signup verification OTP found for email: {}", UserService.maskEmail(sanitizedEmail));
                    return new BusinessException("Invalid or expired verification code.");
                });

        if (verification.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException("Verification code has expired. Please request a new one.");
        }

        if (verification.getAttemptsRemaining() <= 0) {
            throw new BusinessException("Maximum attempts exceeded. Please request a new code.");
        }

        String providedHash = UserService.hashOtp(request.getOtp());
        if (!verification.getOtpHash().equals(providedHash)) {
            verification.setAttemptsRemaining(verification.getAttemptsRemaining() - 1);
            otpVerificationRepository.save(verification);
            throw new BusinessException("Invalid verification code. Attempts remaining: " + verification.getAttemptsRemaining());
        }

        verification.setConsumed(true);
        otpVerificationRepository.save(verification);

        User user = verification.getUser();
        user.setEmailVerified(true);
        user.setAccountStatus("ACTIVE");
        user = userRepository.save(user);

        log.info("User {} successfully verified email.", user.getUsername());
        return userService.buildAuthResponse(user, user.getSessionVersion());
    }

    @Transactional
    public void resendOtp(ResendOtpRequest request) {
        String email = Sanitizer.sanitize(request.getEmail()).toLowerCase().trim();

        var pendingOpt = pendingRegistrationRepository
                .findFirstByEmailIgnoreCaseAndStatusOrderByCreatedAtDesc(email, "PENDING");

        if (pendingOpt.isPresent()) {
            PendingRegistration pending = pendingOpt.get();
            String rawOtp = UserService.generateSecureOtp();
            pending.setOtpHash(UserService.hashOtp(rawOtp));
            pending.setExpiresAt(LocalDateTime.now().plusMinutes(otpExpiryMinutes));
            pending.setAttemptsRemaining(5);
            pendingRegistrationRepository.save(pending);

            otpEmailSender.sendOtpEmail(email, pending.getUsername(), rawOtp, otpExpiryMinutes);
            log.info("Signup OTP resent to pending staging registration for email: {}", UserService.maskEmail(email));
            return;
        }

        Optional<User> userOpt = userRepository.findByEmail(email);
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            if (user.isEmailVerified()) {
                throw new BusinessException("Email is already verified");
            }

            otpVerificationRepository.invalidateExistingOtps(email, "SIGNUP_VERIFICATION");

            String rawOtp = UserService.generateSecureOtp();
            String otpHash = UserService.hashOtp(rawOtp);
            OtpVerification verification = OtpVerification.builder()
                    .user(user)
                    .email(email)
                    .otpHash(otpHash)
                    .purpose("SIGNUP_VERIFICATION")
                    .expiresAt(LocalDateTime.now().plusMinutes(otpExpiryMinutes))
                    .attemptsRemaining(5)
                    .consumed(false)
                    .build();
            otpVerificationRepository.save(verification);

            otpEmailSender.sendOtpEmail(email, user.getUsername(), rawOtp, otpExpiryMinutes);
            log.info("Signup OTP resent to legacy unverified user: {}", UserService.maskEmail(email));
            return;
        }

        throw new BusinessException("No pending registration found for this email");
    }

    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        String email = Sanitizer.sanitize(request.getEmail()).toLowerCase().trim();
        Optional<User> userOpt = userRepository.findByEmail(email);

        if (userOpt.isEmpty()) {
            log.info("Password reset requested for unknown email: {}", UserService.maskEmail(email));
            return;
        }

        User user = userOpt.get();
        otpVerificationRepository.invalidateExistingOtps(email, "PASSWORD_RESET");

        String rawOtp = UserService.generateSecureOtp();
        String otpHash = UserService.hashOtp(rawOtp);
        OtpVerification verification = OtpVerification.builder()
                .user(user)
                .email(email)
                .otpHash(otpHash)
                .purpose("PASSWORD_RESET")
                .expiresAt(LocalDateTime.now().plusMinutes(otpExpiryMinutes))
                .attemptsRemaining(5)
                .consumed(false)
                .build();
        otpVerificationRepository.save(verification);

        otpEmailSender.sendOtpEmail(email, user.getUsername(), rawOtp, otpExpiryMinutes);
        log.info("Password reset OTP generated for user: {}", user.getUsername());
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String email = Sanitizer.sanitize(request.getEmail()).toLowerCase().trim();
        OtpVerification verification = otpVerificationRepository
                .findFirstByEmailIgnoreCaseAndPurposeAndConsumedFalseOrderByCreatedAtDesc(email, "PASSWORD_RESET")
                .or(() -> otpVerificationRepository.findFirstByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc(email, "PASSWORD_RESET"))
                .orElseThrow(() -> new BusinessException("Invalid or expired password reset request."));

        if (verification.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException("Reset code has expired. Please request a new one.");
        }

        if (verification.getAttemptsRemaining() <= 0) {
            throw new BusinessException("Maximum attempts exceeded. Please request a new code.");
        }

        String providedHash = UserService.hashOtp(request.getOtp());
        if (!verification.getOtpHash().equals(providedHash)) {
            verification.setAttemptsRemaining(verification.getAttemptsRemaining() - 1);
            otpVerificationRepository.save(verification);
            throw new BusinessException("Invalid reset code. Attempts remaining: " + verification.getAttemptsRemaining());
        }

        verification.setConsumed(true);
        otpVerificationRepository.save(verification);

        User user = verification.getUser();
        updatePasswordAndInvalidateSessions(user, request.getNewPassword());
        log.info("Password successfully reset for user: {}", user.getUsername());
    }

    @Transactional
    public void requestPasswordChangeOtp(String username, String currentPassword) {
        var user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new BusinessException("Incorrect current password");
        }

        String email = user.getEmail().toLowerCase().trim();
        otpVerificationRepository.invalidateExistingOtps(email, "PASSWORD_CHANGE");

        String rawOtp = UserService.generateSecureOtp();
        String otpHash = UserService.hashOtp(rawOtp);
        OtpVerification verification = OtpVerification.builder()
                .user(user)
                .email(email)
                .otpHash(otpHash)
                .purpose("PASSWORD_CHANGE")
                .expiresAt(LocalDateTime.now().plusMinutes(otpExpiryMinutes))
                .attemptsRemaining(5)
                .consumed(false)
                .build();
        otpVerificationRepository.save(verification);

        otpEmailSender.sendOtpEmail(email, user.getUsername(), rawOtp, otpExpiryMinutes);
        log.info("Password change OTP generated for user: {}", user.getUsername());
    }

    @Transactional
    public void changePassword(String username, ChangePasswordRequest request) {
        var user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (request.getCurrentPassword() == null || !passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new BusinessException("Incorrect current password");
        }

        if (request.getNewPassword() == null || request.getNewPassword().isBlank()) {
            throw new BusinessException("New password is required");
        }

        if (request.getOtp() != null && !request.getOtp().isBlank()) {
            String email = user.getEmail().toLowerCase().trim();
            OtpVerification verification = otpVerificationRepository
                    .findFirstByEmailIgnoreCaseAndPurposeAndConsumedFalseOrderByCreatedAtDesc(email, "PASSWORD_CHANGE")
                    .orElseThrow(() -> new BusinessException("No active password change verification code found. Please request a new code."));

            if (verification.getExpiresAt().isBefore(LocalDateTime.now())) {
                throw new BusinessException("Verification code has expired. Please request a new one.");
            }

            if (verification.getAttemptsRemaining() <= 0) {
                throw new BusinessException("Maximum attempts exceeded. Please request a new code.");
            }

            String providedHash = UserService.hashOtp(request.getOtp());
            if (!verification.getOtpHash().equals(providedHash)) {
                verification.setAttemptsRemaining(verification.getAttemptsRemaining() - 1);
                otpVerificationRepository.save(verification);
                throw new BusinessException("Invalid verification code. Attempts remaining: " + verification.getAttemptsRemaining());
            }

            verification.setConsumed(true);
            otpVerificationRepository.save(verification);
        }

        updatePasswordAndInvalidateSessions(user, request.getNewPassword());
        log.info("Password successfully changed for user: {}", user.getUsername());
    }

    private void updatePasswordAndInvalidateSessions(User user, String rawNewPassword) {
        user.setPassword(passwordEncoder.encode(rawNewPassword));
        userRepository.incrementSessionVersion(user.getUsername());
        if (userSessionCacheService != null) {
            userSessionCacheService.evictSession(user.getUsername());
        }
        long currentVersion = user.getSessionVersion() != null ? user.getSessionVersion() : 0L;
        user.setSessionVersion(currentVersion + 1);
        webSocketConfig.notifyLogout(user.getUsername());
        userRepository.save(user);
    }
}
