package com.speakit.user.controller;

import com.speakit.auth.dto.AuthResponse;
import com.speakit.auth.dto.ChangePasswordRequest;
import com.speakit.auth.dto.RequestPasswordChangeOtpRequest;
import com.speakit.auth.dto.VerifyEmailChangeRequest;
import com.speakit.user.dto.AvatarResponse;
import com.speakit.user.dto.RequestEmailChangeOtpRequest;
import com.speakit.user.dto.RequestProfileUpdateRequest;
import com.speakit.user.dto.UpdateEmailRequest;
import com.speakit.user.dto.UpdateFullNameRequest;
import com.speakit.user.dto.UpdateUsernameRequest;
import com.speakit.user.dto.UpdatePhoneRequest;
import com.speakit.user.dto.UserProfileUpdateRequest;
import com.speakit.shared.aspect.RateLimitAction;
import com.speakit.shared.aspect.RateLimited;
import com.speakit.auth.service.AuthService;
import com.speakit.security.JwtAuthenticationFilter;
import com.speakit.user.service.AccountMaintenanceService;
import com.speakit.user.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.Principal;

@RestController
@RequestMapping("/api/v1/users")
@Slf4j
public class UserController {

    private final UserService userService;
    private final AccountMaintenanceService accountMaintenanceService;
    private final AuthService authService;

    @Autowired
    public UserController(
            UserService userService,
            AccountMaintenanceService accountMaintenanceService,
            AuthService authService
    ) {
        this.userService = userService;
        this.accountMaintenanceService = accountMaintenanceService;
        this.authService = authService;
    }

    @Deprecated(forRemoval = false)
    public UserController(AuthService authService) {
        this.userService = null;
        this.accountMaintenanceService = null;
        this.authService = authService;
    }

    // MARK: - Legacy / Combined Profile Update (Backward Compatibility)
    @PutMapping("/profile")
    public ResponseEntity<AuthResponse> updateProfile(
            @RequestBody UserProfileUpdateRequest request,
            Principal principal,
            HttpServletRequest httpRequest) {
        
        String username = principal.getName();
        log.info("Profile update request for user: {}", username);
        
        AuthResponse response = (userService != null)
                ? userService.updateProfile(username, request)
                : authService.updateProfile(username, request);
        return JwtAuthenticationFilter.okWithAuthCookie(response, httpRequest);
    }

    // MARK: - Separated Full Name Update
    @PutMapping("/full-name")
    public ResponseEntity<AuthResponse> updateFullName(
            @Valid @RequestBody UpdateFullNameRequest request,
            Principal principal) {
        String username = principal.getName();
        log.info("Updating full name for user: {}", username);
        AuthResponse response = (userService != null)
                ? userService.updateFullName(username, request)
                : authService.updateFullName(username, request);
        return ResponseEntity.ok(response);
    }

    // MARK: - Separated Username Update
    @PutMapping("/username")
    public ResponseEntity<AuthResponse> updateUsername(
            @Valid @RequestBody UpdateUsernameRequest request,
            Principal principal,
            HttpServletRequest httpRequest) {
        String username = principal.getName();
        log.info("Updating username for user: {}", username);
        AuthResponse response = (userService != null)
                ? userService.updateUsername(username, request)
                : authService.updateUsername(username, request);
        return JwtAuthenticationFilter.okWithAuthCookie(response, httpRequest);
    }

    // MARK: - Separated Phone Number Update
    @PutMapping({"/phone-number", "/phone"})
    public ResponseEntity<AuthResponse> updatePhoneNumber(
            @Valid @RequestBody UpdatePhoneRequest request,
            Principal principal) {
        String username = principal.getName();
        log.info("Updating phone number for user: {}", username);
        AuthResponse response = (userService != null)
                ? userService.updatePhoneNumber(username, request)
                : authService.updatePhoneNumber(username, request);
        return ResponseEntity.ok(response);
    }

    // MARK: - Separated Email Update (Password Verified Before OTP Dispatch)
    @RateLimited(action = RateLimitAction.PUBLIC)
    @PostMapping("/email/request-otp")
    public ResponseEntity<Void> requestEmailChangeOtp(
            @Valid @RequestBody RequestEmailChangeOtpRequest request,
            Principal principal) {
        String username = principal.getName();
        log.info("Requesting email change OTP for user: {}", username);
        if (userService != null) {
            userService.requestEmailChangeOtp(username, request.getCurrentPassword());
        } else {
            authService.requestEmailChangeOtp(username, request.getCurrentPassword());
        }
        return ResponseEntity.ok().build();
    }

    @RateLimited(action = RateLimitAction.OTP_VERIFY)
    @PutMapping("/email")
    public ResponseEntity<AuthResponse> updateEmail(
            @Valid @RequestBody UpdateEmailRequest request,
            Principal principal,
            HttpServletRequest httpRequest) {
        String username = principal.getName();
        log.info("Updating email for user: {}", username);
        AuthResponse response = (userService != null)
                ? userService.updateEmail(username, request)
                : authService.updateEmail(username, request);
        return JwtAuthenticationFilter.okWithAuthCookie(response, httpRequest);
    }

    @RateLimited(action = RateLimitAction.OTP_VERIFY)
    @PostMapping("/me/verify-email-change")
    public ResponseEntity<AuthResponse> verifyEmailChange(
            @RequestBody VerifyEmailChangeRequest request,
            Principal principal,
            HttpServletRequest httpRequest) {
        
        String username = principal.getName();
        log.info("Verifying email change request for user: {}", username);
        AuthResponse response = (userService != null)
                ? userService.verifyEmailChange(username, request)
                : authService.verifyEmailChange(username, request);
        return JwtAuthenticationFilter.okWithAuthCookie(response, httpRequest);
    }

    @RateLimited(action = RateLimitAction.PUBLIC)
    @PostMapping("/profile/request-update")
    public ResponseEntity<Void> requestProfileUpdate(
            @RequestBody(required = false) RequestProfileUpdateRequest request,
            Principal principal) {
        String username = principal.getName();
        log.info("Requesting profile update OTP for user: {}", username);
        String currentPassword = (request != null) ? request.getCurrentPassword() : null;
        if (userService != null) {
            userService.requestProfileUpdate(username, currentPassword);
        } else {
            authService.requestProfileUpdate(username, currentPassword);
        }
        return ResponseEntity.ok().build();
    }

    @GetMapping("/me")
    public ResponseEntity<AuthResponse> getCurrentUser(Principal principal) {
        String username = principal.getName();
        AuthResponse response = (userService != null)
                ? userService.getUserProfile(username)
                : authService.getUserProfile(username);
        return ResponseEntity.ok(response);
    }

    @RateLimited(action = RateLimitAction.PASSWORD_RESET)
    @PostMapping("/password/request-otp")
    public ResponseEntity<Void> requestPasswordChangeOtp(
            @RequestBody RequestPasswordChangeOtpRequest request,
            Principal principal) {
        String username = principal.getName();
        log.info("Requesting password change OTP for user: {}", username);
        authService.requestPasswordChangeOtp(username, request.getCurrentPassword());
        return ResponseEntity.ok().build();
    }

    // MARK: - Separated Password Change (Supports both /password and /change-password)
    @RateLimited(action = RateLimitAction.PUBLIC)
    @PostMapping({"/password", "/change-password"})
    public ResponseEntity<Void> changePassword(
            @RequestBody ChangePasswordRequest request,
            Principal principal) {
        String username = principal.getName();
        log.info("Changing password for user: {}", username);
        authService.changePassword(username, request);
        return ResponseEntity.ok().build();
    }

    @RateLimited(action = RateLimitAction.PUBLIC)
    @PostMapping("/me/cancel-profile-changes")
    public ResponseEntity<AuthResponse> cancelProfileChanges(
            Principal principal,
            HttpServletRequest httpRequest) {
        String username = principal.getName();
        log.info("Cancelling profile changes request for user: {}", username);
        AuthResponse response = (userService != null)
                ? userService.cancelProfileChanges(username)
                : authService.cancelProfileChanges(username);
        return JwtAuthenticationFilter.okWithAuthCookie(response, httpRequest);
    }

    @RateLimited(action = RateLimitAction.OTP_RESEND)
    @PostMapping("/me/resend-profile-otp")
    public ResponseEntity<Void> resendProfileOtp(Principal principal) {
        String username = principal.getName();
        log.info("Resending profile update OTP for user: {}", username);
        if (userService != null) {
            userService.resendProfileOtp(username);
        } else {
            authService.resendProfileOtp(username);
        }
        return ResponseEntity.ok().build();
    }

    // MARK: - Avatar Upload & Deletion (Cloudflare R2 Object Storage)
    @RateLimited(action = RateLimitAction.PUBLIC)
    @PostMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AvatarResponse> uploadAvatar(
            @RequestParam("file") MultipartFile file,
            Principal principal) throws IOException {
        String username = principal.getName();
        log.info("Uploading avatar for user: {}", username);
        AvatarResponse response = (userService != null)
                ? userService.updateAvatar(username, file)
                : authService.updateAvatar(username, file);
        return ResponseEntity.ok(response);
    }

    @RateLimited(action = RateLimitAction.PUBLIC)
    @DeleteMapping("/avatar")
    public ResponseEntity<AvatarResponse> deleteAvatar(Principal principal) {
        String username = principal.getName();
        log.info("Deleting avatar for user: {}", username);
        AvatarResponse response = (userService != null)
                ? userService.deleteAvatar(username)
                : authService.deleteAvatar(username);
        return ResponseEntity.ok(response);
    }

    // MARK: - Permanent Account Deletion (Apple Guideline 5.1.1v & DPDP Act 2023)
    @RateLimited(action = RateLimitAction.PUBLIC)
    @DeleteMapping("/me")
    public ResponseEntity<java.util.Map<String, String>> deleteAccount(
            @RequestBody(required = false) com.speakit.user.dto.DeleteAccountRequest request,
            Principal principal) {
        if (principal == null || principal.getName() == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED).build();
        }
        String username = principal.getName();
        log.info("Account deletion initiated by user: {}", username);
        java.util.Map<String, String> result = (accountMaintenanceService != null)
                ? accountMaintenanceService.deleteAccount(username, request)
                : authService.deleteAccount(username, request);
        return ResponseEntity.ok(result);
    }
}
