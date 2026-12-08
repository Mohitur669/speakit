package com.speakit.auth.service;

import com.speakit.auth.entity.OtpVerification;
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
import com.speakit.security.JwtAuthenticationFilter;
import com.speakit.security.JwtService;
import com.speakit.stt.repository.LiveSessionTurnRepository;
import com.speakit.stt.repository.SpeechToTextRequestRepository;
import com.speakit.tts.repository.TtsHistoryRepository;
import com.speakit.tts.service.WSTicketService;
import com.speakit.user.dto.UpdateUsernameRequest;
import com.speakit.user.dto.UserProfileUpdateRequest;
import com.speakit.user.entity.User;
import com.speakit.user.repository.UserAvatarHistoryRepository;
import com.speakit.user.repository.UserRepository;
import com.speakit.user.repository.UserSessionProjection;
import com.speakit.user.service.AvatarStorageService;
import com.speakit.user.service.UserSessionCacheService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceUsernameSessionTest {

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
    @Mock private LiveSessionTurnRepository liveSessionTurnRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private LogBackupAuditRepository logBackupAuditRepository;
    @Mock private EmailService emailService;
    @Mock private DiscordService discordService;

    private UserSessionCacheService realSessionCache;
    private AuthService authService;
    private JwtAuthenticationFilter jwtFilter;

    private AtomicReference<String> persistedUsername;
    private AtomicLong persistedSessionVersion;
    private User activeUser;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        realSessionCache = new UserSessionCacheService(userRepository);
        authService = new AuthService(
                userRepository, pendingRegistrationRepository, passwordEncoder, jwtService,
                otpVerificationRepository, otpEmailSender, wsTicketService, webSocketConfig,
                ttsHistoryRepository, speechToTextRequestRepository, subscriptionService,
                avatarStorageService, userAvatarHistoryRepository, realSessionCache,
                liveSessionTurnRepository, subscriptionRepository, paymentRepository,
                logBackupAuditRepository, emailService, discordService
        );
        jwtFilter = new JwtAuthenticationFilter(jwtService, realSessionCache, userRepository);

        persistedUsername = new AtomicReference<>("olduser");
        persistedSessionVersion = new AtomicLong(8L);
        activeUser = User.builder()
                .id(11L)
                .username("olduser")
                .email("olduser@example.com")
                .password("hashed")
                .role("ROLE_USER")
                .planType(PlanType.PRO)
                .subscriptionStatus(SubscriptionStatus.ACTIVE)
                .planExpiry(LocalDateTime.now().plusDays(30))
                .sessionVersion(8L)
                .build();

        when(userRepository.findByUsername(anyString())).thenAnswer(inv -> {
            String query = inv.getArgument(0);
            if (persistedUsername.get().equalsIgnoreCase(query)) {
                return Optional.of(activeUser);
            }
            return Optional.empty();
        });
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User saved = inv.getArgument(0);
            persistedUsername.set(saved.getUsername());
            persistedSessionVersion.set(saved.getSessionVersion());
            return saved;
        });
        when(userRepository.findSessionAndPlanByUsername(anyString())).thenAnswer(inv -> {
            String query = inv.getArgument(0);
            if (!persistedUsername.get().equalsIgnoreCase(query)) {
                return Optional.empty();
            }
            UserSessionProjection proj = mock(UserSessionProjection.class);
            lenient().when(proj.getSessionVersion()).thenReturn(persistedSessionVersion.get());
            lenient().when(proj.getRole()).thenReturn("ROLE_USER");
            lenient().when(proj.getId()).thenReturn(11L);
            lenient().when(proj.getPlanType()).thenReturn(PlanType.PRO);
            lenient().when(proj.getSubscriptionStatus()).thenReturn(SubscriptionStatus.ACTIVE);
            lenient().when(proj.getPlanExpiry()).thenReturn(LocalDateTime.now().plusDays(30));
            lenient().when(proj.getIsActive()).thenReturn(true);
            return Optional.of(proj);
        });

        when(jwtService.generateToken(any(), any())).thenReturn("new-jwt-token");
        when(jwtService.extractUsername("old-jwt-token")).thenReturn("olduser");
        when(jwtService.extractSessionVersion("old-jwt-token")).thenReturn(8L);
        lenient().when(jwtService.isTokenValid(eq("old-jwt-token"), any())).thenReturn(true);
        lenient().when(subscriptionService.getMonthlyCharacterLimit(any())).thenReturn(5000);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void updateUsername_immediatelyInvalidatesOldJwtSessionCacheAndWebSockets() throws Exception {
        // Warm cache with olduser session first
        MockHttpServletRequest beforeReq = new MockHttpServletRequest("GET", "/api/tts/usage");
        beforeReq.setServletPath("/api/tts/usage");
        beforeReq.addHeader("Authorization", "Bearer old-jwt-token");
        jwtFilter.doFilter(beforeReq, new MockHttpServletResponse(), mock(FilterChain.class));
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        SecurityContextHolder.clearContext();

        UpdateUsernameRequest req = new UpdateUsernameRequest();
        req.setUsername("newuser");
        authService.updateUsername("olduser", req);

        assertTrue(persistedSessionVersion.get() > 8L, "sessionVersion must increment on username change");
        verify(webSocketConfig).notifyLogout("olduser");

        // Immediately send request with old JWT without waiting 60s for cache expiry
        MockHttpServletRequest afterReq = new MockHttpServletRequest("GET", "/api/tts/usage");
        afterReq.setServletPath("/api/tts/usage");
        afterReq.addHeader("Authorization", "Bearer old-jwt-token");
        jwtFilter.doFilter(afterReq, new MockHttpServletResponse(), mock(FilterChain.class));

        assertNull(SecurityContextHolder.getContext().getAuthentication(),
                "Old JWT for previous username must be rejected immediately without waiting 60s cache TTL");
    }

    @Test
    void updateProfile_withUsernameChange_immediatelyInvalidatesOldSession() throws Exception {
        // Warm cache with olduser session first
        MockHttpServletRequest beforeReq = new MockHttpServletRequest("GET", "/api/tts/usage");
        beforeReq.setServletPath("/api/tts/usage");
        beforeReq.addHeader("Authorization", "Bearer old-jwt-token");
        jwtFilter.doFilter(beforeReq, new MockHttpServletResponse(), mock(FilterChain.class));
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        SecurityContextHolder.clearContext();

        byte[] sha = MessageDigest.getInstance("SHA-256").digest("123456".getBytes(StandardCharsets.UTF_8));
        OtpVerification otp = OtpVerification.builder()
                .user(activeUser)
                .email("olduser@example.com")
                .purpose("PROFILE_UPDATE")
                .otpHash(Base64.getEncoder().encodeToString(sha))
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .attemptsRemaining(5)
                .consumed(false)
                .build();
        when(otpVerificationRepository.findFirstByEmailIgnoreCaseAndPurposeAndConsumedFalseOrderByCreatedAtDesc(
                "olduser@example.com", "PROFILE_UPDATE")).thenReturn(Optional.of(otp));

        when(passwordEncoder.matches("secret", "hashed")).thenReturn(true);

        UserProfileUpdateRequest req = new UserProfileUpdateRequest();
        req.setCurrentPassword("secret");
        req.setOtp("123456");
        req.setUsername("renameduser");
        authService.updateProfile("olduser", req);

        assertTrue(persistedSessionVersion.get() > 8L, "sessionVersion must increment on profile username change");
        verify(webSocketConfig).notifyLogout("olduser");

        MockHttpServletRequest afterReq = new MockHttpServletRequest("GET", "/api/tts/usage");
        afterReq.setServletPath("/api/tts/usage");
        afterReq.addHeader("Authorization", "Bearer old-jwt-token");
        jwtFilter.doFilter(afterReq, new MockHttpServletResponse(), mock(FilterChain.class));

        assertNull(SecurityContextHolder.getContext().getAuthentication(),
                "Old JWT must be rejected immediately after updateProfile username change");
    }
}
