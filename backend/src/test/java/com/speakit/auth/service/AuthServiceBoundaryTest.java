package com.speakit.auth.service;

import com.speakit.user.controller.UserController;
import com.speakit.user.service.AccountMaintenanceService;
import com.speakit.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class AuthServiceBoundaryTest {

    @Test
    void authServiceAutowiredConstructorHasReducedDependencies() {
        Constructor<?> autowiredCtor = Arrays.stream(AuthService.class.getConstructors())
                .filter(c -> c.isAnnotationPresent(Autowired.class))
                .findFirst()
                .orElseThrow(() -> new AssertionError("AuthService must declare an @Autowired constructor"));

        assertTrue(autowiredCtor.getParameterCount() <= 12,
                "AuthService @Autowired constructor must have <= 12 deps, got: " + autowiredCtor.getParameterCount());
    }

    @Test
    void userServiceOwnsProfileAndAvatarMethods() {
        assertDoesNotThrow(() -> UserService.class.getMethod("getUserProfile", String.class));
        assertDoesNotThrow(() -> UserService.class.getMethod("updateAvatar", String.class, org.springframework.web.multipart.MultipartFile.class));
        assertDoesNotThrow(() -> UserService.class.getMethod("deleteAvatar", String.class));
        assertDoesNotThrow(() -> UserService.class.getMethod("updateUsername", String.class, com.speakit.user.dto.UpdateUsernameRequest.class));
        assertDoesNotThrow(() -> UserService.class.getMethod("updateProfile", String.class, com.speakit.user.dto.UserProfileUpdateRequest.class));
    }

    @Test
    void accountMaintenanceServiceOwnsDeletionAndScheduledPurge() throws Exception {
        Method deleteMethod = AccountMaintenanceService.class.getMethod(
                "deleteAccount", String.class, com.speakit.user.dto.DeleteAccountRequest.class);
        assertNotNull(deleteMethod);

        Method maintenancePurge = AccountMaintenanceService.class.getMethod("purgeStaleUnverifiedAccounts");
        assertTrue(maintenancePurge.isAnnotationPresent(Scheduled.class),
                "AccountMaintenanceService.purgeStaleUnverifiedAccounts must carry @Scheduled");

        Method authPurge = AuthService.class.getMethod("purgeStaleUnverifiedAccounts");
        assertFalse(authPurge.isAnnotationPresent(Scheduled.class),
                "AuthService must not keep @Scheduled after moving maintenance to AccountMaintenanceService");
    }

    @Test
    void userControllerDelegatesToUserServiceAndAccountMaintenanceService() {
        Constructor<?> autowiredCtor = Arrays.stream(UserController.class.getConstructors())
                .filter(c -> c.isAnnotationPresent(Autowired.class))
                .findFirst()
                .orElseThrow(() -> new AssertionError("UserController must declare an @Autowired constructor"));

        var paramTypes = Arrays.asList(autowiredCtor.getParameterTypes());
        assertTrue(paramTypes.contains(UserService.class));
        assertTrue(paramTypes.contains(AccountMaintenanceService.class));
        assertTrue(paramTypes.contains(AuthService.class));
    }
}
