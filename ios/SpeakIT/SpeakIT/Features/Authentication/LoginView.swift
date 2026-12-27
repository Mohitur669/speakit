//
//  LoginView.swift
//  SpeakIT
//
//  Login screen faithfully implementing 01_Login.svg.
//

import SwiftUI

struct LoginView: View {
    @Environment(AppState.self) private var appState
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    
    @State private var usernameOrEmail: String = ""
    @State private var password: String = ""
    @State private var isLoading: Bool = false
    @State private var errorMessage: String? = nil
    @State private var successMessage: String? = nil
    @State private var showSignUp: Bool = false
    @State private var showForgotPasswordSheet: Bool = false
    @State private var showEmailVerificationSheet: Bool = false
    @State private var verificationEmail: String = ""
    
    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    brandHeader
                    formFields
                    forgotPasswordRow
                    signInButton
                    signUpLink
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
            .navigationDestination(isPresented: $showSignUp) {
                SignUpView()
            }
            .sheet(isPresented: $showForgotPasswordSheet) {
                ForgotPasswordSheet(onSuccess: {
                    self.successMessage = "Password reset successfully! You can now sign in with your new password."
                })
            }
            .sheet(isPresented: $showEmailVerificationSheet) {
                EmailVerificationSheet(email: verificationEmail) {
                    self.successMessage = "Account verified successfully! Welcome to SpeakIT."
                }
            }
            .speakITToast(successMessage: $successMessage, errorMessage: $errorMessage, bottomPadding: 20)
        }
    }
    
    // MARK: - Subviews
    
    @ViewBuilder
    private var brandHeader: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 10) {
                Image(systemName: "waveform.circle.fill")
                    .font(.speakitTitleLarge)
                    .foregroundColor(Color.speakitPrimary)
                    .accessibilityHidden(true)
                Text("SpeakIT")
                    .font(.speakitHeadline.weight(.bold))
                    .foregroundColor(Color.speakitAccentText)
            }
            .padding(.top, dynamicTypeSize.isAccessibilitySize ? 12 : 24)
            
            Text("Sign in to SpeakIT")
                .font(.speakitTitleLarge)
                .foregroundColor(Color.speakitTextPrimary)
                .padding(.top, 10)
            
            Text("Convert text and PDFs to speech, or transcribe audio.")
                .font(.speakitSecondary)
                .foregroundColor(Color.speakitTextSecondary)
                .padding(.top, 8)
                .padding(.bottom, dynamicTypeSize.isAccessibilitySize ? 20 : 32)
        }
    }
    
    @ViewBuilder
    private var formFields: some View {
        VStack(spacing: 14) {
            SpeakITTextField(
                placeholder: "Phone, email or username",
                text: $usernameOrEmail,
                icon: "person.fill",
                keyboardType: .default,
                autoCapitalization: .never,
                textContentType: .username
            )
            .accessibilityIdentifier("login.username")
            
            SpeakITTextField(
                placeholder: "Password",
                text: $password,
                icon: "lock.fill",
                isSecure: true,
                textContentType: .password
            )
            .accessibilityIdentifier("login.password")
        }
    }
    
    @ViewBuilder
    private var forgotPasswordRow: some View {
        HStack {
            if !dynamicTypeSize.isAccessibilitySize {
                Spacer()
            }
            Button(action: {
                HapticManager.shared.selection()
                showForgotPasswordSheet = true
            }) {
                Text("Forgot Password?")
                    .font(.speakitSecondary.weight(.semibold))
                    .foregroundColor(Color.speakitAccentText)
                    .multilineTextAlignment(dynamicTypeSize.isAccessibilitySize ? .leading : .trailing)
                    .frame(minHeight: SpeakITSpacing.minTouchTarget)
                    .contentShape(Rectangle())
            }
            .padding(.top, 4)
            if dynamicTypeSize.isAccessibilitySize {
                Spacer()
            }
        }
    }
    
    @ViewBuilder
    private var signInButton: some View {
        SpeakITButton(
            title: "Sign In",
            style: .primary,
            isLoading: isLoading,
            isEnabled: !usernameOrEmail.trimmingCharacters(in: .whitespaces).isEmpty && !password.isEmpty
        ) {
            performLogin()
        }
        .accessibilityIdentifier("login.signIn")
        .padding(.top, 16)
    }
    
    @ViewBuilder
    private var signUpLink: some View {
        HStack {
            Spacer()
            Button(action: {
                HapticManager.shared.selection()
                showSignUp = true
            }) {
                HStack(spacing: 4) {
                    Text("Don't have an account?")
                        .foregroundColor(Color.speakitTextSecondary)
                    Text("Create one")
                        .fontWeight(.semibold)
                        .foregroundColor(Color.speakitAccentText)
                }
                .font(.speakitSecondary)
                .frame(minHeight: SpeakITSpacing.minTouchTarget)
                .contentShape(Rectangle())
            }
            Spacer()
        }
        .padding(.top, 20)
        .padding(.bottom, 24)
    }
    
    // MARK: - Login Action
    private func performLogin() {
        errorMessage = nil
        isLoading = true
        
        // Dismiss keyboard so system registers form submission with credentials context
        UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
        
        let normalizedLogin = usernameOrEmail.trimmingCharacters(in: .whitespaces).lowercased()
        
        Task {
            do {
                struct LoginRequest: Codable {
                    let username: String
                    let password: String
                }
                
                struct LoginResponse: Codable {
                    let token: String
                    let username: String?
                    let fullName: String?
                    let email: String?
                    let phoneNumber: String?
                    let avatarStorageKey: String?
                    let role: String?
                    let planType: String?
                    let subscriptionStatus: String?
                    let planExpiry: String?
                    let characterLimit: Int?
                    let charactersUsed: Int?
                    let dailyCount: Int?
                    let dailyLimit: Int?
                }
                
                let reqBody = try JSONEncoder().encode(LoginRequest(username: normalizedLogin, password: password))
                let response: LoginResponse = try await HTTPClient.shared.request(.login, method: "POST", body: reqBody)
                
                await MainActor.run {
                    self.isLoading = false
                    let resolvedPlan = PlanType(rawValue: (response.planType ?? "FREE").uppercased()) ?? .free
                    let resolvedExpiry = response.planExpiry.flatMap { User.parseDate($0) }
                    let user = User(
                        username: response.username ?? normalizedLogin,
                        email: response.email ?? "",
                        fullName: response.fullName,
                        role: response.role ?? "ROLE_USER",
                        planType: resolvedPlan,
                        subscriptionStatus: response.subscriptionStatus ?? "ACTIVE",
                        planExpiry: resolvedExpiry,
                        characterLimit: response.characterLimit,
                        charactersUsed: response.charactersUsed ?? 0,
                        phoneNumber: response.phoneNumber,
                        avatarStorageKey: response.avatarStorageKey,
                        dailyCount: response.dailyCount ?? 0,
                        dailyLimit: response.dailyLimit ?? 20
                    )
                    HapticManager.shared.success()
                    self.appState.login(token: response.token, user: user)
                }
            } catch {
                await MainActor.run {
                    self.isLoading = false
                    if case APIError.emailNotVerified(let email) = error {
                        HapticManager.shared.warning()
                        self.verificationEmail = email.isEmpty ? (normalizedLogin.contains("@") ? normalizedLogin : "") : email
                        self.showEmailVerificationSheet = true
                    } else if case APIError.unauthorized = error {
                        HapticManager.shared.error()
                        self.errorMessage = "Invalid username or password. Please try again."
                    } else if case APIError.networkError = error {
                        HapticManager.shared.error()
                        self.errorMessage = "Unable to connect to the server. Please check your internet connection and try again."
                    } else {
                        HapticManager.shared.error()
                        self.errorMessage = error.userFriendlyMessage
                    }
                }
            }
        }
    }
}

#Preview {
    LoginView()
        .environment(AppState.shared)
}
