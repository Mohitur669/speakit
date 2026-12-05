//
//  EditProfileSheet.swift
//  SpeakIT
//
//  Sheet for updating user profile attributes with password pre-verification and OTP validation.
//

import SwiftUI

struct EditProfileSheet: View {
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss
    var onSuccess: () -> Void
    
    @State private var fullName: String = ""
    @State private var username: String = ""
    @State private var email: String = ""
    @State private var phoneNumber: String = ""
    @State private var currentPassword: String = ""
    @State private var otp: String = ""
    
    @State private var step: Int = 1 // 1: Edit & Password, 2: OTP Entry
    @State private var isLoading: Bool = false
    @State private var errorMessage: String? = nil
    @State private var cooldownSeconds: Int = 0
    @State private var cooldownTask: Task<Void, Never>? = nil
    
    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    if step == 1 {
                        step1EditAndVerifyPasswordView
                    } else {
                        step2OtpVerificationView
                    }
                }
                .padding(.horizontal, SpeakITSpacing.screenMargin)
                .padding(.top, 16)
                .padding(.bottom, 24)
            }
            .background(Color.speakitScreenBackground.ignoresSafeArea())
            .navigationTitle(step == 1 ? "Edit Profile" : "Verify Changes")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") {
                        dismiss()
                    }
                }
            }
            .onAppear {
                if let u = appState.currentUser {
                    self.fullName = u.fullName
                    self.username = u.username
                    self.email = u.email
                    self.phoneNumber = u.phoneNumber ?? ""
                }
            }
            .onDisappear {
                cooldownTask?.cancel()
            }
            .onChange(of: username) { _, newValue in
                // Disallow special characters and symbols (allow only lowercase a-z, 0-9, and . _ -)
                let allowed = CharacterSet(charactersIn: "abcdefghijklmnopqrstuvwxyz0123456789._-")
                let lowercased = newValue.lowercased()
                let filtered = lowercased.unicodeScalars.filter { allowed.contains($0) }
                let sanitized = String(String.UnicodeScalarView(filtered)).prefix(50)
                if username != String(sanitized) {
                    username = String(sanitized)
                }
            }
            .speakITToast(message: $errorMessage, style: .error, bottomPadding: 20)
        }
    }
    
    // MARK: - Step 1: Form & Password Verification
    @ViewBuilder
    private var step1EditAndVerifyPasswordView: some View {
        VStack(alignment: .leading, spacing: 16) {
            VStack(alignment: .leading, spacing: 6) {
                Text("Full Name")
                    .font(.speakitCaption.weight(.semibold))
                    .foregroundColor(Color.speakitTextSecondary)
                SpeakITTextField(placeholder: "Full Name", text: $fullName, icon: "person.crop.circle")
            }
            
            VStack(alignment: .leading, spacing: 6) {
                Text("Username")
                    .font(.speakitCaption.weight(.semibold))
                    .foregroundColor(Color.speakitTextSecondary)
                SpeakITTextField(placeholder: "Username", text: $username, icon: "at", autoCapitalization: .never)
            }
            
            VStack(alignment: .leading, spacing: 6) {
                Text("Email Address")
                    .font(.speakitCaption.weight(.semibold))
                    .foregroundColor(Color.speakitTextSecondary)
                SpeakITTextField(placeholder: "Email Address", text: $email, icon: "envelope.fill", keyboardType: .emailAddress, autoCapitalization: .never)
            }
            
            VStack(alignment: .leading, spacing: 6) {
                Text("Phone Number (Optional)")
                    .font(.speakitCaption.weight(.semibold))
                    .foregroundColor(Color.speakitTextSecondary)
                SpeakITTextField(placeholder: "Phone Number", text: $phoneNumber, icon: "phone", keyboardType: .phonePad)
            }
            
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Text("Confirm With Current Password")
                        .font(.speakitCaption.weight(.bold))
                        .foregroundColor(Color.speakitTextPrimary)
                    Text("*")
                        .foregroundColor(Color.speakitDestructive)
                }
                
                Text("Your password is required to verify your identity before an OTP is sent.")
                    .font(.speakitCaptionSmall)
                    .foregroundColor(Color.speakitTextSecondary)
                
                SpeakITTextField(
                    placeholder: "Enter current password",
                    text: $currentPassword,
                    icon: "lock.fill",
                    isSecure: true,
                    textContentType: .password
                )
            }
            .padding(.top, 4)
            
            SpeakITButton(
                title: "Request Verification Code",
                style: .primary,
                isLoading: isLoading,
                isEnabled: isFormValid
            ) {
                requestUpdateOtpWithPassword()
            }
            .padding(.top, 8)
        }
    }
    
    // MARK: - Step 2: OTP Verification
    @ViewBuilder
    private var step2OtpVerificationView: some View {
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
                    Text("Verification Required")
                        .font(.speakitHeadline)
                        .foregroundColor(Color.speakitTextPrimary)
                    Text("A 6-digit OTP code was sent to your registered email.")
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
                    requestUpdateOtpWithPassword()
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
                title: "Confirm & Save Changes",
                style: .primary,
                isLoading: isLoading,
                isEnabled: otp.trimmingCharacters(in: .whitespaces).count >= 6
            ) {
                submitProfileUpdate()
            }
            .padding(.top, 8)
        }
    }
    
    private var isFormValid: Bool {
        !fullName.trimmingCharacters(in: .whitespaces).isEmpty &&
        username.trimmingCharacters(in: .whitespaces).count >= 3 &&
        !email.trimmingCharacters(in: .whitespaces).isEmpty &&
        !currentPassword.isEmpty
    }
    
    // MARK: - Actions
    private func requestUpdateOtpWithPassword() {
        errorMessage = nil
        isLoading = true
        
        Task {
            do {
                struct RequestUpdatePayload: Codable {
                    let currentPassword: String
                }
                let body = try JSONEncoder().encode(RequestUpdatePayload(currentPassword: currentPassword))
                let _: EmptyResponse = try await HTTPClient.shared.request(.requestProfileUpdate, method: "POST", body: body)
                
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
    
    private func submitProfileUpdate() {
        errorMessage = nil
        isLoading = true
        
        let cleanOtp = otp.trimmingCharacters(in: .whitespacesAndNewlines).filter { $0.isNumber }
        let cleanUsername = username.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let cleanEmail = email.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let cleanPhone = phoneNumber.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanFullName = fullName.trimmingCharacters(in: .whitespacesAndNewlines)
        
        Task {
            do {
                struct ProfileUpdatePayload: Codable {
                    let fullName: String
                    let username: String
                    let email: String
                    let phoneNumber: String?
                    let currentPassword: String
                    let otp: String
                }
                
                let body = try JSONEncoder().encode(ProfileUpdatePayload(
                    fullName: cleanFullName,
                    username: cleanUsername,
                    email: cleanEmail,
                    phoneNumber: cleanPhone.isEmpty ? nil : cleanPhone,
                    currentPassword: currentPassword,
                    otp: cleanOtp
                ))
                
                let updatedUser: User = try await HTTPClient.shared.request(.updateProfile, method: "PUT", body: body)
                
                await MainActor.run {
                    self.isLoading = false
                    self.appState.currentUser = updatedUser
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
