package com.speakit.shared.aspect;

import com.speakit.auth.dto.AuthRequest;
import com.speakit.config.RateLimitConfig;
import com.speakit.shared.exception.RateLimitExceededException;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RateLimitAspectTest {

    private RateLimitAspect aspect;

    static class DummyAuthController {
        @RateLimited(action = RateLimitAction.AUTH)
        public String login(AuthRequest request) {
            return "ok";
        }
    }

    @BeforeEach
    void setUp() {
        RateLimitConfig config = new RateLimitConfig();
        ReflectionTestUtils.setField(config, "defaultCapacity", 5L);
        ReflectionTestUtils.setField(config, "defaultRefillTokens", 5L);
        ReflectionTestUtils.setField(config, "defaultRefillDurationMinutes", 1L);
        aspect = new RateLimitAspect(config.rateLimitBuckets(), config);
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    private ProceedingJoinPoint authJoinPoint(String username) throws Throwable {
        Method method = DummyAuthController.class.getMethod("login", AuthRequest.class);
        MethodSignature sig = mock(MethodSignature.class);
        when(sig.getMethod()).thenReturn(method);

        ProceedingJoinPoint pjp = mock(ProceedingJoinPoint.class);
        when(pjp.getSignature()).thenReturn(sig);
        AuthRequest req = new AuthRequest();
        req.setUsername(username);
        when(pjp.getArgs()).thenReturn(new Object[]{req});
        when(pjp.proceed()).thenReturn("ok");
        return pjp;
    }

    private MockHttpServletRequest iosRequest(String ip) {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("CF-Connecting-IP", ip);
        req.addHeader("User-Agent", "SpeakIT/1 CFNetwork/1498.700.2 Darwin/23.6.0");
        req.addHeader("Accept-Language", "en-US,en;q=0.9");
        req.addHeader("Accept-Encoding", "gzip, deflate, br");
        return req;
    }

    @Test
    void distinctIosUsersBehindDifferentIps_withIdenticalHeaders_haveIndependentBuckets() throws Throwable {
        // Exhaust AUTH bucket (capacity = max(3, 5/2) = 3) for user 1 on IP 1
        for (int i = 0; i < 3; i++) {
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(iosRequest("198.51.100.1")));
            assertDoesNotThrow(() -> aspect.enforceRateLimit(authJoinPoint("alice")));
        }

        // User 1's 4th attempt is rate-limited
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(iosRequest("198.51.100.1")));
        assertThrows(RateLimitExceededException.class, () -> aspect.enforceRateLimit(authJoinPoint("alice")));

        // User 2 on a different IP with identical iOS headers must NOT be blocked
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(iosRequest("198.51.100.2")));
        assertDoesNotThrow(() -> aspect.enforceRateLimit(authJoinPoint("bob")),
                "Unrelated iOS user on distinct IP must not share device-fingerprint bucket");
    }

    @Test
    void sameUserAcrossRotatingIps_stillBlockedByUserBucket() throws Throwable {
        for (int i = 0; i < 3; i++) {
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(iosRequest("198.51.100." + (10 + i))));
            assertDoesNotThrow(() -> aspect.enforceRateLimit(authJoinPoint("targetuser")));
        }

        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(iosRequest("198.51.100.99")));
        assertThrows(RateLimitExceededException.class, () -> aspect.enforceRateLimit(authJoinPoint("targetuser")));
    }

    @Test
    void directAttackerRotatingForgedCfHeader_sharesSingleRateLimitBucket() throws Throwable {
        for (int i = 0; i < 3; i++) {
            final int attempt = i;
            MockHttpServletRequest req = new MockHttpServletRequest();
            req.setRemoteAddr("198.51.100.77");
            req.addHeader("CF-Connecting-IP", "203.0.113." + (10 + attempt));
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
            assertDoesNotThrow(() -> aspect.enforceRateLimit(authJoinPoint("victim" + attempt)));
        }

        MockHttpServletRequest fourthAttempt = new MockHttpServletRequest();
        fourthAttempt.setRemoteAddr("198.51.100.77");
        fourthAttempt.addHeader("CF-Connecting-IP", "203.0.113.99");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(fourthAttempt));
        assertThrows(RateLimitExceededException.class, () -> aspect.enforceRateLimit(authJoinPoint("victim99")),
                "Rotating spoofed CF-Connecting-IP from an untrusted origin peer must hit the same rate-limit bucket");
    }

    @Test
    void userControllerChangePassword_enforcesAuthRateLimit() throws Exception {
        Method m = com.speakit.user.controller.UserController.class.getMethod(
                "changePassword",
                com.speakit.auth.dto.ChangePasswordRequest.class,
                java.security.Principal.class
        );
        RateLimited annotation = m.getAnnotation(RateLimited.class);
        org.junit.jupiter.api.Assertions.assertNotNull(annotation);
        org.junit.jupiter.api.Assertions.assertEquals(RateLimitAction.AUTH, annotation.action(),
                "changePassword must enforce AUTH rate limiting rather than PUBLIC");
    }

    @Test
    void createAuthBucket_usesDedicatedAuthCapacityIndependentOfDefaultCapacity() throws Throwable {
        RateLimitConfig highDefaultConfig = new RateLimitConfig();
        ReflectionTestUtils.setField(highDefaultConfig, "defaultCapacity", 100L);
        ReflectionTestUtils.setField(highDefaultConfig, "defaultRefillTokens", 100L);
        ReflectionTestUtils.setField(highDefaultConfig, "defaultRefillDurationMinutes", 1L);
        RateLimitAspect dedicatedAspect = new RateLimitAspect(highDefaultConfig.rateLimitBuckets(), highDefaultConfig);

        for (int i = 0; i < 3; i++) {
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(iosRequest("198.51.100.88")));
            assertDoesNotThrow(() -> dedicatedAspect.enforceRateLimit(authJoinPoint("bob")));
        }

        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(iosRequest("198.51.100.88")));
        assertThrows(RateLimitExceededException.class, () -> dedicatedAspect.enforceRateLimit(authJoinPoint("bob")),
                "AUTH rate limit must stay strict regardless of high default PUBLIC/API capacity");
    }
}
