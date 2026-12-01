//
//  ChangePasswordSheet.swift
//  SpeakIT
//
//  Sheet for changing user password with complexity checklist and OTP validation.
//

import SwiftUI

struct ChangePasswordSheet: View {
    @Environment(\.dismiss) private var dismiss
    var onSuccess: () -> Void
    
    @State private var currentPassword: String = ""
    @State private var newPassword: String = ""
    @State private var confirmPassword: String = ""
    @State private var otp: String = ""
    
    @State private var step: Int = 1 // 1: Password entry & OTP request, 2: OTP verification
    @State private var isLoading: Bool = false
    @State private var errorMessage: String? = nil
    @State private var cooldownSeconds: Int = 0
    @State private var cooldownTask: Task<Void, Never>? = nil
    
    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    if step == 1 {
                        step1PasswordsView
                    } else {
                        step2OtpView
                    }
                }
                .padding(.horizontal, SpeakITSpacing.screenMargin)
                .padding(.top, 16)
                .padding(.bottom, 36)
            }
            .background(Color.speakitScreenBackground.ignoresSafeArea())
            .scrollDismissesKeyboard(.interactively)
            .navigationTitle(step == 1 ? "Change Password" : "Verify Password Change")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") {
                        dismiss()
                    }
                }
            }
            .onDisappear {
                cooldownTask?.cancel()
            }
            .speakITToast(message: $errorMessage, style: .error, bottomPadding: 20)
        }
        .presentationDetents([.large])
    }
    
    // MARK: - Step 1: Passwords
    @ViewBuilder
    private var step1PasswordsView: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text("Enter your current password and choose a strong new password.")
                .font(.speakitCaption)
                .foregroundColor(Color.speakitTextSecondary)
            
            // Current Password
            VStack(alignment: .leading, spacing: 6) {
                Text("Current Password *")
                    .font(.speakitCaption.weight(.semibold))
                    .foregroundColor(Color.speakitTextSecondary)
                
                SpeakITTextField(
                    placeholder: "Enter current password",
                    text: $currentPassword,
                    icon: "lock.fill",
                    isSecure: true,
                    textContentType: .password
                )
            }
            
            // New Password
            VStack(alignment: .leading, spacing: 6) {
                Text("New Password *")
                    .font(.speakitCaption.weight(.semibold))
                    .foregroundColor(Color.speakitTextSecondary)
                
                SpeakITTextField(
                    placeholder: "Enter new password",
                    text: $newPassword,
                    icon: "lock.fill",
                    isSecure: true,
                    textContentType: .newPassword
                )
            }
            
            // Confirm Password
            VStack(alignment: .leading, spacing: 6) {
                Text("Confirm New Password *")
                    .font(.speakitCaption.weight(.semibold))
                    .foregroundColor(Color.speakitTextSecondary)
                
                SpeakITTextField(
                    placeholder: "Confirm new password",
                    text: $confirmPassword,
                    icon: "lock.fill",
                    isSecure: true,
                    textContentType: .newPassword
                )
            }
            
            // Checklist
            VStack(alignment: .leading, spacing: 8) {
                Text("Password Requirements:")
                    .font(.speakitCaption.weight(.bold))
                    .foregroundColor(Color.speakitTextPrimary)
                
                policyRow(title: "At least 8 characters", isMet: newPassword.count >= 8)
                policyRow(title: "Contains uppercase letter (A-Z)", isMet: newPassword.range(of: "[A-Z]", options: .regularExpression) != nil)
                policyRow(title: "Contains lowercase letter (a-z)", isMet: newPassword.range(of: "[a-z]", options: .regularExpression) != nil)
                policyRow(title: "Contains a number (0-9)", isMet: newPassword.range(of: "[0-9]", options: .regularExpression) != nil)
                policyRow(title: "Contains a special character (!@#$%^&*)", isMet: newPassword.range(of: "[!@#$%^&*(),.?\":{}|<>]", options: .regularExpression) != nil)
                policyRow(title: "Passwords match", isMet: !newPassword.isEmpty && newPassword == confirmPassword)
            }
            .padding(14)
            .background(Color.speakitCardSurface)
            .cornerRadius(12)
            .overlay(
                RoundedRectangle(cornerRadius: 12)
                    .stroke(Color.speakitBorder, lineWidth: 1)
            )
            
            SpeakITButton(
                title: "Send Verification Code",
                style: .primary,
                isLoading: isLoading,
                isEnabled: isPasswordFormValid
            ) {
                requestPasswordOtp()
            }
            .padding(.top, 8)
        }
    }
    
    // MARK: - Step 2: OTP
    @ViewBuilder
    private var step2OtpView: some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack(spacing: 12) {
                ZStack {
                    Circle()
                        .fill(Color.speakitPrimary.opacity(0.12))
                        .frame(width: 44, height: 44)
                    Image(systemName: "lock.shield.fill")
                        .foregroundColor(Color.speakitAccentText)
                        .font(.speakitHeadline)
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text("Confirm Password Change")
                        .font(.speakitHeadline)
                        .foregroundColor(Color.speakitTextPrimary)
                    Text("Enter the 6-digit OTP code sent to your email.")
                        .font(.speakitCaption)
                        .foregroundColor(Color.speakitTextSecondary)
                }
            }
            
            VStack(alignment: .leading, spacing: 6) {
                Text("Verification Code (OTP) *")
                    .font(.speakitCaption.weight(.semibold))
                    .foregroundColor(Color.speakitTextSecondary)
                
                SpeakITTextField(
                    placeholder: "Enter 6-digit code",
                    text: $otp,
                    icon: "number",
                    keyboardType: .numberPad
                )
            }
            
            HStack {
                Button(action: {
                    requestPasswordOtp()
                }) {
                    if cooldownSeconds > 0 {
                        Text("Resend code in \(cooldownSeconds)s")
                            .font(.speakitCaption.weight(.medium))
                            .foregroundColor(Color.speakitTextTertiary)
                    } else {
                        Text("Resend Code")
                            .font(.speakitCaption.weight(.semibold))
                            .foregroundColor(Color.speakitAccentText)
                    }
                }
                .frame(minHeight: SpeakITSpacing.minTouchTarget)
                .disabled(cooldownSeconds > 0 || isLoading)
                
                Spacer()
            }
            
            SpeakITButton(
                title: "Confirm & Update Password",
                style: .primary,
                isLoading: isLoading,
                isEnabled: otp.trimmingCharacters(in: .whitespaces).count >= 6
            ) {
                submitPasswordChange()
            }
            .padding(.top, 8)
        }
    }
    
    private var isPasswordFormValid: Bool {
        !currentPassword.isEmpty &&
        newPassword.count >= 8 &&
        newPassword.range(of: "[A-Z]", options: .regularExpression) != nil &&
        newPassword.range(of: "[a-z]", options: .regularExpression) != nil &&
        newPassword.range(of: "[0-9]", options: .regularExpression) != nil &&
        newPassword.range(of: "[!@#$%^&*(),.?\":{}|<>]", options: .regularExpression) != nil &&
        newPassword == confirmPassword
    }
    
    private func policyRow(title: String, isMet: Bool) -> some View {
        HStack(spacing: 8) {
            Image(systemName: isMet ? "checkmark.circle.fill" : "circle")
                .font(.speakitCaption)
                .foregroundColor(isMet ? Color.speakitAccentText : Color.speakitTextTertiary)
            
            Text(title)
                .font(.speakitCaption)
                .foregroundColor(isMet ? Color.speakitTextPrimary : Color.speakitTextSecondary)
        }
    }
    
    // MARK: - Actions
    private func requestPasswordOtp() {
        errorMessage = nil
        isLoading = true
        
        Task {
            do {
                struct RequestPasswordOtpPayload: Codable {
                    let currentPassword: String
                }
                let body = try JSONEncoder().encode(RequestPasswordOtpPayload(currentPassword: currentPassword))
                let _: EmptyResponse = try await HTTPClient.shared.request(.requestPasswordChangeOtp, method: "POST", body: body)
                
                await MainActor.run {
                    self.isLoading = false
                    self.startCooldown()
                    self.step = 2
                }
            } catch {
                await MainActor.run {
                    self.isLoading = false
                    self.errorMessage = error.userFriendlyMessage
                }
            }
        }
    }
    
    private func submitPasswordChange() {
        errorMessage = nil
        isLoading = true
        let cleanOtp = otp.trimmingCharacters(in: .whitespacesAndNewlines).filter { $0.isNumber }
        
        Task {
            do {
                struct PasswordChangePayload: Codable {
                    let currentPassword: String
                    let newPassword: String
                    let otp: String
                }
                
                let body = try JSONEncoder().encode(PasswordChangePayload(
                    currentPassword: currentPassword,
                    newPassword: newPassword,
                    otp: cleanOtp
                ))
                let _: EmptyResponse = try await HTTPClient.shared.request(.changePassword, method: "POST", body: body)
                
                await MainActor.run {
                    self.isLoading = false
                    self.dismiss()
                    self.onSuccess()
                }
            } catch {
                await MainActor.run {
                    self.isLoading = false
                    self.errorMessage = error.userFriendlyMessage
                }
            }
        }
    }
    
    private func startCooldown() {
        cooldownTask?.cancel()
        cooldownSeconds = 60
        cooldownTask = Task {
            while cooldownSeconds > 0 && !Task.isCancelled {
                try? await Task.sleep(for: .seconds(1))
                if !Task.isCancelled && cooldownSeconds > 0 {
                    await MainActor.run {
                        cooldownSeconds -= 1
                    }
                }
            }
        }
    }
}
