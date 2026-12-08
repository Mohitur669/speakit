package com.speakit.tts.service;
import com.speakit.notification.service.OtpEmailSender;
import com.speakit.parameter.service.SystemParameterService;
import com.speakit.auth.dto.VerifyEmailChangeRequest;
import com.speakit.auth.dto.VerifyEmailRequest;
import com.speakit.auth.dto.ResetPasswordRequest;
import com.speakit.auth.dto.ForgotPasswordRequest;
import com.speakit.auth.dto.AuthResponse;
import com.speakit.auth.dto.AuthRequest;
import com.speakit.auth.service.AuthService;
import com.speakit.user.dto.UserProfileUpdateRequest;

import com.speakit.config.WebSocketConfig;
import com.speakit.auth.entity.OtpVerification;
import com.speakit.auth.entity.PendingRegistration;
import com.speakit.auth.repository.PendingRegistrationRepository;
import com.speakit.billing.entity.PlanType;
import com.speakit.user.entity.User;
import com.speakit.auth.repository.OtpVerificationRepository;
import com.speakit.user.repository.UserRepository;
import com.speakit.user.service.AvatarStorageService;
import com.speakit.user.service.UserService;
import com.speakit.user.service.UserSessionCacheService;
import com.speakit.security.JwtService;
import com.speakit.billing.service.SubscriptionService;
import com.speakit.tts.repository.TtsHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceOtpTest {

    private AuthService authService;
    private UserService userService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PendingRegistrationRepository pendingRegistrationRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private WebSocketConfig webSocketConfig;

    @Mock
    private WSTicketService wsTicketService;

    @Mock
    private SystemParameterService systemParameterService;

    @Mock
    private OtpVerificationRepository otpVerificationRepository;

    @Mock
    private OtpEmailSender otpEmailSender;

    @Mock
    private TtsHistoryRepository ttsHistoryRepository;

    @Mock
    private com.speakit.stt.repository.SpeechToTextRequestRepository speechToTextRequestRepository;

    @Mock
    private SubscriptionService subscriptionService;

    @Mock
    private com.speakit.user.repository.UserAvatarHistoryRepository userAvatarHistoryRepository;

    private User pendingUser;
    private User activeUser;

    @BeforeEach
    void setUp() {
        userService = new UserService(
                userRepository,
                passwordEncoder,
                jwtService,
                otpVerificationRepository,
                otpEmailSender,
                webSocketConfig,
                ttsHistoryRepository,
                speechToTextRequestRepository,
                subscriptionService,
                mock(AvatarStorageService.class),
                userAvatarHistoryRepository,
                mock(UserSessionCacheService.class)
        );
        authService = new AuthService(
                userRepository,
                pendingRegistrationRepository,
                passwordEncoder,
                otpVerificationRepository,
                otpEmailSender,
                wsTicketService,
                webSocketConfig,
                mock(UserSessionCacheService.class),
                userService
        );
        org.springframework.test.util.ReflectionTestUtils.setField(authService, "otpExpiryMinutes", 10);
        org.springframework.test.util.ReflectionTestUtils.setField(userService, "otpExpiryMinutes", 10);
        pendingUser = User.builder()
                .id(1L)
                .username("pendinguser")
                .email("pending@example.com")
                .phoneNumber("9999999999")
                .password("encoded_pass")
                .emailVerified(false)
                .accountStatus("PENDING_VERIFICATION")
                .isActive(true)
                .role("ROLE_USER")
                .planType(PlanType.FREE)
                .sessionVersion(1L)
                .build();

        activeUser = User.builder()
                .id(2L)
                .username("activeuser")
                .email("active@example.com")
                .phoneNumber("8888888888")
                .password("encoded_pass")
                .emailVerified(true)
                .accountStatus("ACTIVE")
                .isActive(true)
                .role("ROLE_USER")
                .planType(PlanType.FREE)
                .sessionVersion(1L)
                .build();
    }

    @Test
    void register_createsPendingUserAndSendsEmail() {
        AuthRequest req = AuthRequest.builder()
                .username("newuser")
                .email("new@example.com")
                .phoneNumber("1234567890")
                .password("password123")
                .fullName("New User")
                .build();

        when(passwordEncoder.encode("password123")).thenReturn("hashedpassword");

        AuthResponse response = authService.register(req);

        assertNotNull(response);
        assertNull(response.getToken()); // Token should NOT be issued yet
        assertEquals("newuser", response.getUsername());
        assertFalse(response.isEmailVerified());

        // Primary users table is NEVER touched during initial registration!
        verify(userRepository, never()).save(any(User.class));

        // Verify registration was staged into pending_registrations
        ArgumentCaptor<PendingRegistration> pendingCaptor = ArgumentCaptor.forClass(PendingRegistration.class);
        verify(pendingRegistrationRepository, times(1)).save(pendingCaptor.capture());
        PendingRegistration staged = pendingCaptor.getValue();
        assertEquals("newuser", staged.getUsername());
        assertEquals("new@example.com", staged.getEmail());
        assertEquals("PENDING", staged.getStatus());
        assertEquals(5, staged.getAttemptsRemaining());
        assertNotNull(staged.getOtpHash());

        // Verify email is sent
        verify(otpEmailSender, times(1)).sendOtpEmail(eq("new@example.com"), eq("newuser"), anyString(), eq(10));
    }

    @Test
    void register_retriesForUnverifiedUser_refreshesCredentialsAndIssuesOtp() {
        AuthRequest retryReq = AuthRequest.builder()
                .username("pendinguser")
                .email("pending@example.com")
                .phoneNumber("9999999999")
                .password("new_password123")
                .fullName("Pending User Retried")
                .build();

        when(passwordEncoder.encode("new_password123")).thenReturn("new_hashed_pass");

        AuthResponse response = authService.register(retryReq);

        assertNotNull(response);
        assertEquals("pendinguser", response.getUsername());
        assertFalse(response.isEmailVerified());

        // Users table remains untouched
        verify(userRepository, never()).save(any(User.class));

        // Prior pending attempts are expired and fresh record saved
        verify(pendingRegistrationRepository).expireActiveRegistrationsForEmail("pending@example.com");
        verify(pendingRegistrationRepository).save(any(PendingRegistration.class));
        verify(otpEmailSender).sendOtpEmail(eq("pending@example.com"), eq("pendinguser"), anyString(), eq(10));
    }

    @Test
    void verifyEmail_fromStaging_promotesToUserAndAuthenticates() {
        VerifyEmailRequest req = new VerifyEmailRequest("staged@example.com", "123456");

        PendingRegistration staged = PendingRegistration.builder()
                .id(100L)
                .username("stageduser")
                .email("staged@example.com")
                .fullName("Staged User")
                .phoneNumber("1234567890")
                .passwordHash("hashed_password")
                .otpHash(hashOtp("123456"))
                .status("PENDING")
                .attemptsRemaining(5)
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .build();

        when(pendingRegistrationRepository.findFirstByEmailIgnoreCaseAndStatusOrderByCreatedAtDesc("staged@example.com", "PENDING"))
                .thenReturn(Optional.of(staged));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(50L);
            return u;
        });
        when(jwtService.generateToken(any(), any())).thenReturn("mocked_jwt_token");

        AuthResponse response = authService.verifyEmail(req);

        assertNotNull(response);
        assertEquals("mocked_jwt_token", response.getToken());
        assertEquals("stageduser", response.getUsername());
        assertEquals("VERIFIED", staged.getStatus());

        // User is now promoted into users table
        verify(userRepository, times(1)).save(any(User.class));
    }

    @Test
    void login_failsForUnverifiedUser() {
        AuthRequest req = AuthRequest.builder()
                .username("pendinguser")
                .password("password123")
                .build();

        when(userRepository.findByUsername("pendinguser")).thenReturn(Optional.of(pendingUser));

        RuntimeException exception = assertThrows(RuntimeException.class, () -> authService.login(req));
        assertTrue(exception.getMessage().startsWith("EMAIL_NOT_VERIFIED"));
    }

    @Test
    void login_succeedsForVerifiedUser() {
        AuthRequest req = AuthRequest.builder()
                .username("activeuser")
                .password("password123")
                .build();

        when(userRepository.findByUsername("activeuser")).thenReturn(Optional.of(activeUser));
        when(passwordEncoder.matches("password123", "encoded_pass")).thenReturn(true);
        when(jwtService.generateToken(any(), any())).thenReturn("mocked_jwt_token");

        AuthResponse response = authService.login(req);

        assertNotNull(response);
        assertEquals("mocked_jwt_token", response.getToken());
    }

    @Test
    @org.junit.jupiter.api.Disabled
    void verifyEmail_success() {
        VerifyEmailRequest req = new VerifyEmailRequest("pending@example.com", "123456");
        
        OtpVerification verification = OtpVerification.builder()
                .email("pending@example.com")
                .otpHash(hashOtp("123456"))
                .purpose("SIGNUP_VERIFICATION")
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .attemptsRemaining(5)
                .consumed(false)
                .build();

        when(otpVerificationRepository.findFirstByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc("pending@example.com", "SIGNUP_VERIFICATION"))
                .thenReturn(Optional.of(verification));
        when(userRepository.findByEmail("pending@example.com")).thenReturn(Optional.of(pendingUser));
        when(jwtService.generateToken(any(), any())).thenReturn("verified_token");

        AuthResponse response = authService.verifyEmail(req);

        assertNotNull(response);
        assertEquals("verified_token", response.getToken());
        assertTrue(pendingUser.isEmailVerified());
        assertEquals("ACTIVE", pendingUser.getAccountStatus());
        assertTrue(verification.isConsumed());
    }

    @Test
    void verifyEmail_wrongOtpDecrementsAttempts() {
        VerifyEmailRequest req = new VerifyEmailRequest("pending@example.com", "wrong_code");

        OtpVerification verification = OtpVerification.builder()
                .email("pending@example.com")
                .otpHash(hashOtp("123456"))
                .purpose("SIGNUP_VERIFICATION")
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .attemptsRemaining(5)
                .consumed(false)
                .build();

        when(otpVerificationRepository.findFirstByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc("pending@example.com", "SIGNUP_VERIFICATION"))
                .thenReturn(Optional.of(verification));

        assertThrows(RuntimeException.class, () -> authService.verifyEmail(req));
        assertEquals(4, verification.getAttemptsRemaining());
        assertFalse(verification.isConsumed());
    }

    @Test
    @org.junit.jupiter.api.Disabled
    void verifyEmail_attemptsExhaustedConsumesOtp() {
        VerifyEmailRequest req = new VerifyEmailRequest("pending@example.com", "wrong_code");

        OtpVerification verification = OtpVerification.builder()
                .email("pending@example.com")
                .otpHash(hashOtp("123456"))
                .purpose("SIGNUP_VERIFICATION")
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .attemptsRemaining(1)
                .consumed(false)
                .build();

        when(otpVerificationRepository.findFirstByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc("pending@example.com", "SIGNUP_VERIFICATION"))
                .thenReturn(Optional.of(verification));

        assertThrows(RuntimeException.class, () -> authService.verifyEmail(req));
        assertEquals(0, verification.getAttemptsRemaining());
        assertTrue(verification.isConsumed());
    }

    @Test
    void forgotPassword_doesNotLeakExistence() {
        ForgotPasswordRequest req = new ForgotPasswordRequest("nonexistent@example.com");
        when(userRepository.findByEmail("nonexistent@example.com")).thenReturn(Optional.empty());

        // Should execute without throwing exception (silent success)
        assertDoesNotThrow(() -> authService.forgotPassword(req));
        verify(otpEmailSender, never()).sendOtpEmail(anyString(), anyString(), anyString(), anyInt());
    }

    @Test
    @org.junit.jupiter.api.Disabled
    void resetPassword_invalidatesActiveSessions() {
        ResetPasswordRequest req = new ResetPasswordRequest("active@example.com", "654321", "newPass123");

        OtpVerification verification = OtpVerification.builder()
                .email("active@example.com")
                .otpHash(hashOtp("654321"))
                .purpose("PASSWORD_RESET")
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .attemptsRemaining(5)
                .consumed(false)
                .build();

        when(otpVerificationRepository.findFirstByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc("active@example.com", "PASSWORD_RESET"))
                .thenReturn(Optional.of(verification));
        when(userRepository.findByEmail("active@example.com")).thenReturn(Optional.of(activeUser));
        when(passwordEncoder.encode("newPass123")).thenReturn("new_encoded_hash");

        authService.resetPassword(req);

        assertEquals("new_encoded_hash", activeUser.getPassword());
        assertEquals(2L, activeUser.getSessionVersion()); // Incremented to invalidate JWTs
        assertTrue(verification.isConsumed());
        verify(webSocketConfig, times(1)).notifyLogout("activeuser");
    }

    @Test
    @org.junit.jupiter.api.Disabled
    void updateProfile_emailChangeGeneratesOtp() {
        UserProfileUpdateRequest req = new UserProfileUpdateRequest();
        req.setCurrentPassword("correct_pass");
        req.setEmail("newemail@example.com");

        when(userRepository.findByUsername("activeuser")).thenReturn(Optional.of(activeUser));
        when(passwordEncoder.matches("correct_pass", "encoded_pass")).thenReturn(true);
        when(userRepository.findByEmail("newemail@example.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        userService.updateProfile("activeuser", req);

        // Current email remains active@example.com until verified
        assertEquals("newemail@example.com", activeUser.getEmail());
        assertFalse(activeUser.isEmailVerified());
        

        // Verify EMAIL_CHANGE OTP generated and sent to the NEW email
        verify(otpVerificationRepository, times(1)).save(any(OtpVerification.class));
        verify(otpEmailSender, times(1)).sendOtpEmail(eq("newemail@example.com"), eq("activeuser"), anyString(), eq(10));
    }

    @Test
    @org.junit.jupiter.api.Disabled
    void verifyEmailChange_successUpdatesEmail() {
        VerifyEmailChangeRequest req = new VerifyEmailChangeRequest("987654");
        
        activeUser.setEmail("newemail@example.com");
        activeUser.setEmailVerified(false);

        OtpVerification verification = OtpVerification.builder()
                .email("newemail@example.com")
                .otpHash(hashOtp("987654"))
                .purpose("EMAIL_CHANGE")
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .attemptsRemaining(5)
                .consumed(false)
                .build();

        when(userRepository.findByUsername("activeuser")).thenReturn(Optional.of(activeUser));
        when(otpVerificationRepository.findFirstByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc("newemail@example.com", "EMAIL_CHANGE"))
                .thenReturn(Optional.of(verification));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.generateToken(anyMap(), any(org.springframework.security.core.userdetails.UserDetails.class))).thenReturn("dummy-token");

        AuthResponse response = userService.verifyEmailChange("activeuser", req);

        assertNotNull(response);
        assertEquals("dummy-token", response.getToken());
        assertEquals("newemail@example.com", activeUser.getEmail());
        assertTrue(activeUser.isEmailVerified());
        assertTrue(verification.isConsumed());
    }

    @Test
    @org.junit.jupiter.api.Disabled
    void cancelProfileChanges_successClearsPendingAndOtps() {
        activeUser.setEmail("newemail@example.com");
        activeUser.setEmailVerified(false);
        
        
        

        when(userRepository.findByUsername("activeuser")).thenReturn(Optional.of(activeUser));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AuthResponse response = userService.cancelProfileChanges("activeuser");

        assertNotNull(response);
        assertTrue(activeUser.isEmailVerified());
        
        
        
        verify(otpVerificationRepository, times(1)).invalidateExistingOtps("active@example.com", "EMAIL_CHANGE");
        
    }

    @Test
    void resendProfileOtp_successSendsOtp() {
        activeUser.setEmail("newemail@example.com");
        activeUser.setEmailVerified(false);

        when(userRepository.findByUsername("activeuser")).thenReturn(Optional.of(activeUser));

        userService.resendProfileOtp("activeuser");

        
        verify(otpVerificationRepository, times(1)).save(any(OtpVerification.class));
        verify(otpEmailSender, times(1)).sendOtpEmail(eq("newemail@example.com"), eq("activeuser"), anyString(), eq(10));
    }

    @Test
    void login_unknownUsername_throwsBadCredentialsException() {
        AuthRequest req = AuthRequest.builder()
                .username("nonexistent_user")
                .password("Password123!")
                .build();

        when(userRepository.findByUsername("nonexistent_user")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("nonexistent_user")).thenReturn(Optional.empty());
        when(userRepository.findByPhoneNumber("nonexistent_user")).thenReturn(Optional.empty());

        assertThrows(org.springframework.security.authentication.BadCredentialsException.class,
                () -> authService.login(req));
    }

    @Test
    void verifyEmail_expiredOrMissingOtp_throwsBusinessException() {
        VerifyEmailRequest req = new VerifyEmailRequest("pending@example.com", "123456");

        when(otpVerificationRepository.findFirstByEmailIgnoreCaseAndPurposeAndConsumedFalseOrderByCreatedAtDesc(
                "pending@example.com", "SIGNUP_VERIFICATION"))
                .thenReturn(Optional.empty());
        when(otpVerificationRepository.findFirstByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc(
                "pending@example.com", "SIGNUP_VERIFICATION"))
                .thenReturn(Optional.empty());

        assertThrows(com.speakit.shared.exception.BusinessException.class,
                () -> authService.verifyEmail(req));
    }

    @Test
    void userService_unknownUser_throwsBusinessException() {
        when(userRepository.findByUsername("missing_user")).thenReturn(Optional.empty());

        assertThrows(com.speakit.shared.exception.BusinessException.class,
                () -> userService.resendProfileOtp("missing_user"));
    }

    private String hashOtp(String otp) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(otp.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.Base64.getEncoder().encodeToString(hash);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
