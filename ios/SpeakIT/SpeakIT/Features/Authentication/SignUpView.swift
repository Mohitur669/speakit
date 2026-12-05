//
//  SignUpView.swift
//  SpeakIT
//
//  Registration screen supporting native user creation.
//

import SwiftUI

struct SignUpView: View {
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss
    
    @State private var fullName: String = ""
    @State private var username: String = ""
    @State private var email: String = ""
    @State private var phoneNumber: String = ""
    @State private var password: String = ""
    @State private var confirmPassword: String = ""
    @State private var isSubmitting: Bool = false
    @State private var isLoading: Bool = false
    @State private var errorMessage: String? = nil
    @State private var showVerificationSheet: Bool = false
    @State private var registeredEmail: String = ""
    
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                Text("Create Account")
                    .font(.speakitTitleLarge)
                    .foregroundColor(Color.speakitTextPrimary)
                    .padding(.top, 16)
                
                Text("Start converting text to speech and transcribing audio.")
                    .font(.speakitSecondary)
                    .foregroundColor(Color.speakitTextSecondary)
                    .padding(.top, 6)
                    .padding(.bottom, 24)
                
                VStack(spacing: 14) {
                    SpeakITTextField(placeholder: "Full Name", text: $fullName, icon: "person.crop.circle", autoCapitalization: .words, textContentType: .name)
                    SpeakITTextField(
                        placeholder: "Username (3+ characters)",
                        text: $username,
                        icon: "at",
                        autoCapitalization: .never,
                        textContentType: isSubmitting ? .username : nil
                    )
                    SpeakITTextField(placeholder: "Email Address", text: $email, icon: "envelope.fill", keyboardType: .emailAddress, autoCapitalization: .never, textContentType: .emailAddress)
                    SpeakITTextField(placeholder: "Phone Number (Optional)", text: $phoneNumber, icon: "phone", keyboardType: .phonePad, textContentType: .telephoneNumber)
                    SpeakITTextField(
                        placeholder: "Password (8+ characters)",
                        text: $password,
                        icon: "lock.fill",
                        isSecure: true,
                        textContentType: isSubmitting ? .newPassword : .oneTimeCode
                    )
                    SpeakITTextField(
                        placeholder: "Confirm Password",
                        text: $confirmPassword,
                        icon: "lock.shield.fill",
                        isSecure: true,
                        textContentType: isSubmitting ? .newPassword : .oneTimeCode
                    )
                }
                
                if let hint = validationHint {
                    Text(hint)
                        .font(.speakitCaption)
                        .foregroundColor(Color.speakitTextSecondary)
                        .padding(.top, 12)
                }
                
                SpeakITButton(
                    title: "Create Account",
                    style: .primary,
                    isLoading: isLoading,
                    isEnabled: isFormValid
                ) {
                    performSignUp()
                }
                .padding(.top, 16)
                
                HStack {
                    Spacer()
                    Button(action: {
                        HapticManager.shared.selection()
                        dismiss()
                    }) {
                        HStack(spacing: 4) {
                            Text("Already have an account?")
                                .foregroundColor(Color.speakitTextSecondary)
                            Text("Sign In")
                                .fontWeight(.semibold)
                                .foregroundColor(Color.speakitAccentText)
                        }
                        .font(.speakitSecondary)
                        .frame(minHeight: SpeakITSpacing.minTouchTarget)
                        .contentShape(Rectangle())
                    }
                    Spacer()
                }
                .padding(.top, 16)
                .padding(.bottom, 24)
            }
            .padding(.horizontal, SpeakITSpacing.screenMargin)
        }
        .background(Color.speakitScreenBackground.ignoresSafeArea())
        .scrollDismissesKeyboard(.interactively)
        .toolbar {
            ToolbarItemGroup(placement: .keyboard) {
                Spacer()
                Button("Done") {
                    UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
                }
            }
        }
        .speakITToast(message: $errorMessage, style: .error, bottomPadding: 20)
        .navigationBarTitleDisplayMode(.inline)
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
        .onChange(of: phoneNumber) { _, newValue in
            let digits = newValue.filter { $0.isNumber }
            let truncated = String(digits.prefix(15))
            if phoneNumber != truncated {
                phoneNumber = truncated
            }
        }
        .onChange(of: password) { _, _ in
            if isSubmitting {
                isSubmitting = false
            }
        }
        .onChange(of: confirmPassword) { _, _ in
            if isSubmitting {
                isSubmitting = false
            }
        }
        .sheet(isPresented: $showVerificationSheet) {
            EmailVerificationSheet(email: registeredEmail) {
                self.dismiss()
            }
        }
    }
    
    private var validationHint: String? {
        if !username.isEmpty && username.count < 3 {
            return "Username must be at least 3 characters."
        }
        if !phoneNumber.isEmpty && !(7...15).contains(phoneNumber.count) {
            return "Phone number must be 7 to 15 digits."
        }
        if !password.isEmpty && password.count < 8 {
            return "Password must be at least 8 characters."
        }
        if !confirmPassword.isEmpty && password != confirmPassword {
            return "Passwords do not match."
        }
        return nil
    }
    
    private var isFormValid: Bool {
        !fullName.trimmingCharacters(in: .whitespaces).isEmpty &&
        username.count >= 3 &&
        !email.trimmingCharacters(in: .whitespaces).isEmpty &&
        password.count >= 8 &&
        password == confirmPassword &&
        (phoneNumber.isEmpty || (7...15).contains(phoneNumber.count))
    }
    
    private func performSignUp() {
        errorMessage = nil
        isSubmitting = true
        isLoading = true
        
        // Dismiss keyboard so system registers form submission
        UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
        
        let normalizedEmail = email.trimmingCharacters(in: .whitespaces).lowercased()
        let normalizedUsername = username.trimmingCharacters(in: .whitespaces).lowercased()
        let cleanPhone = phoneNumber.trimmingCharacters(in: .whitespacesAndNewlines)
        
        Task {
            do {
                struct RegisterRequest: Codable {
                    let fullName: String?
                    let username: String
                    let email: String
                    let phoneNumber: String?
                    let password: String
                }
                
                struct AuthResponse: Codable {
                    let token: String?
                    let username: String?
                    let fullName: String?
                    let email: String?
                    let phoneNumber: String?
                    let role: String?
                    let planType: String?
                    let subscriptionStatus: String?
                    let planExpiry: String?
                    let characterLimit: Int?
                    let charactersUsed: Int?
                }
                
                let reqBody = try JSONEncoder().encode(RegisterRequest(
                    fullName: fullName.trimmingCharacters(in: .whitespaces).isEmpty ? nil : fullName.trimmingCharacters(in: .whitespaces),
                    username: normalizedUsername,
                    email: normalizedEmail,
                    phoneNumber: cleanPhone.isEmpty ? nil : cleanPhone,
                    password: password
                ))
                
                let response: AuthResponse = try await HTTPClient.shared.request(.register, method: "POST", body: reqBody)
                
                await MainActor.run {
                    self.isLoading = false
                    HapticManager.shared.success()
                    if let token = response.token {
                        let resolvedPlan = PlanType(rawValue: (response.planType ?? "FREE").uppercased()) ?? .free
                        let resolvedExpiry = response.planExpiry.flatMap { User.parseDate($0) }
                        let user = User(
                            username: response.username ?? normalizedUsername,
                            email: response.email ?? normalizedEmail,
                            fullName: fullName.isEmpty ? nil : fullName,
                            role: response.role ?? "ROLE_USER",
                            planType: resolvedPlan,
                            subscriptionStatus: response.subscriptionStatus ?? "ACTIVE",
                            planExpiry: resolvedExpiry,
                            characterLimit: response.characterLimit,
                            charactersUsed: response.charactersUsed ?? 0,
                            phoneNumber: response.phoneNumber ?? (cleanPhone.isEmpty ? nil : cleanPhone)
                        )
                        self.appState.login(token: token, user: user)
                    } else {
                        // User created in PENDING_VERIFICATION status
                        self.registeredEmail = normalizedEmail
                        self.showVerificationSheet = true
                    }
                }
            } catch {
                await MainActor.run {
                    self.isLoading = false
                    HapticManager.shared.error()
                    self.errorMessage = error.userFriendlyMessage
                }
            }
        }
    }
}
