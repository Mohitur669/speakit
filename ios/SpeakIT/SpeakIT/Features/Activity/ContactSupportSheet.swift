//
//  ContactSupportSheet.swift
//  SpeakIT
//
//  Native in-app Contact & Support view integrated with backend /api/contact and Telegram notifications.
//

import SwiftUI

struct ContactSubmissionRequest: Codable {
    let firstName: String
    let lastName: String
    let email: String
    let topic: String
    let message: String
    let website: String?
}

struct ContactSubmissionResponse: Codable {
    let message: String
}

struct ContactSupportSheet: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(AppState.self) private var appState
    
    @State private var firstName: String = ""
    @State private var lastName: String = ""
    @State private var email: String = ""
    @State private var selectedTopicKey: String = "support"
    @State private var messageText: String = ""
    @State private var isSubmitting: Bool = false
    @State private var hasPrefilled: Bool = false
    @AppStorage("hapticsEnabled") private var hapticsEnabled: Bool = true
    
    @State private var successBanner: String? = nil
    @State private var errorBanner: String? = nil
    @State private var dismissTimerTask: Task<Void, Never>? = nil
    
    init(initialTopicKey: String = "support") {
        self._selectedTopicKey = State(initialValue: initialTopicKey)
    }
    
    private let topicOptions: [(key: String, label: String)] = [
        ("support", "Technical Support"),
        ("billing", "Billing & Subscriptions"),
        ("enterprise", "Enterprise Sales"),
        ("feedback", "Product Feedback")
    ]
    
    private var selectedTopicLabel: String {
        topicOptions.first(where: { $0.key == selectedTopicKey })?.label ?? "Technical Support"
    }
    
    private var isFormValid: Bool {
        let cleanFirst = firstName.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanLast = lastName.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanEmail = email.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanMsg = messageText.trimmingCharacters(in: .whitespacesAndNewlines)
        
        return !cleanFirst.isEmpty &&
               !cleanLast.isEmpty &&
               cleanEmail.contains("@") && cleanEmail.contains(".") &&
               cleanMsg.count >= 10
    }
    
    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    // Header
                    VStack(alignment: .leading, spacing: 6) {
                        Text("Get in Touch")
                            .font(.speakitTitleLarge)
                            .foregroundColor(Color.speakitTextPrimary)
                        
                        Text("Need technical assistance, billing help, or have product feedback? Reach out and our team will be notified directly.")
                            .font(.speakitSecondary)
                            .foregroundColor(Color.speakitTextSecondary)
                    }
                    .padding(.top, 8)
                    
                    // Contact Channels
                    VStack(spacing: 12) {
                        contactChannelCard(
                            icon: "envelope.fill",
                            title: "Email Support",
                            detail: "support@mohitur.com",
                            actionTitle: "Send Email"
                        ) {
                            openEmailApp(to: "support@mohitur.com", subject: "SpeakIT iOS Support")
                        }
                        
                        /*
                        // Hidden: Developer Community feature is not ready yet
                        contactChannelCard(
                            icon: "bubble.left.and.bubble.right.fill",
                            title: "Developer Community",
                            detail: "Join our community discussions & updates",
                            actionTitle: "Discord"
                        ) {
                            if let url = URL(string: "https://discord.gg/speakit") {
                                openURL(url)
                            }
                        }
                        */
                        
                        contactChannelCard(
                            icon: "shield.checkerboard",
                            title: "Grievance Officer",
                            detail: "grievance@mohitur.com",
                            actionTitle: "Contact"
                        ) {
                            openEmailApp(to: "grievance@mohitur.com", subject: "SpeakIT Grievance")
                        }
                    }
                    
                    // In-App Inquiry Form
                    VStack(alignment: .leading, spacing: 16) {
                        Text("SEND A MESSAGE")
                            .font(.speakitCaptionSmall.weight(.bold))
                            .foregroundColor(Color.speakitTextTertiary)
                            .tracking(0.5)
                        
                        // Name Fields Row
                        HStack(spacing: 12) {
                            VStack(alignment: .leading, spacing: 6) {
                                Text("First Name")
                                    .font(.speakitCaption.weight(.semibold))
                                    .foregroundColor(Color.speakitTextPrimary)
                                
                                TextField("First name", text: $firstName)
                                    .padding(.horizontal, 14)
                                    .frame(minHeight: SpeakITSpacing.inputHeight)
                                    .background(Color.speakitCard)
                                    .cornerRadius(12)
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 12)
                                            .stroke(Color.speakitBorder, lineWidth: 1)
                                    )
                                    .font(.speakitSecondary)
                                    .foregroundColor(Color.speakitTextPrimary)
                            }
                            
                            VStack(alignment: .leading, spacing: 6) {
                                Text("Last Name")
                                    .font(.speakitCaption.weight(.semibold))
                                    .foregroundColor(Color.speakitTextPrimary)
                                
                                TextField("Last name", text: $lastName)
                                    .padding(.horizontal, 14)
                                    .frame(minHeight: SpeakITSpacing.inputHeight)
                                    .background(Color.speakitCard)
                                    .cornerRadius(12)
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 12)
                                            .stroke(Color.speakitBorder, lineWidth: 1)
                                    )
                                    .font(.speakitSecondary)
                                    .foregroundColor(Color.speakitTextPrimary)
                            }
                        }
                        
                        // Email Field
                        VStack(alignment: .leading, spacing: 6) {
                            HStack {
                                Text("Email Address")
                                    .font(.speakitCaption.weight(.semibold))
                                    .foregroundColor(Color.speakitTextPrimary)
                                
                                Spacer()
                                
                                Text("Editable")
                                    .font(.speakitCaptionSmall.weight(.medium))
                                    .foregroundColor(Color.speakitAccentText)
                            }
                            
                            TextField("your.email@example.com", text: $email)
                                .textInputAutocapitalization(.never)
                                .keyboardType(.emailAddress)
                                .textContentType(.emailAddress)
                                .autocorrectionDisabled(true)
                                .padding(.horizontal, 14)
                                .frame(minHeight: SpeakITSpacing.inputHeight)
                                .background(Color.speakitCard)
                                .cornerRadius(12)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 12)
                                        .stroke(Color.speakitBorder, lineWidth: 1)
                                )
                                .font(.speakitSecondary)
                                .foregroundColor(Color.speakitTextPrimary)
                            
                            Text("Pre-filled from your profile. You can edit this if you lost access to your email or need replies sent elsewhere.")
                                .font(.speakitCaptionSmall)
                                .foregroundColor(Color.speakitTextSecondary)
                        }
                        
                        // Topic Selector
                        VStack(alignment: .leading, spacing: 6) {
                            Text("Topic")
                                .font(.speakitCaption.weight(.semibold))
                                .foregroundColor(Color.speakitTextPrimary)
                            
                            Menu {
                                ForEach(topicOptions, id: \.key) { option in
                                    Button {
                                        selectedTopicKey = option.key
                                    } label: {
                                        if selectedTopicKey == option.key {
                                            Label(option.label, systemImage: "checkmark")
                                        } else {
                                            Text(option.label)
                                        }
                                    }
                                }
                            } label: {
                                HStack {
                                    Text(selectedTopicLabel)
                                        .font(.speakitSecondary.weight(.medium))
                                        .foregroundColor(Color.speakitTextPrimary)
                                    Spacer()
                                    Image(systemName: "chevron.up.chevron.down")
                                        .font(.speakitCaptionSmall.weight(.semibold))
                                        .foregroundColor(Color.speakitTextTertiary)
                                }
                                .padding(.horizontal, 14)
                                .frame(minHeight: SpeakITSpacing.inputHeight)
                                .background(Color.speakitCard)
                                .cornerRadius(12)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 12)
                                        .stroke(Color.speakitBorder, lineWidth: 1)
                                )
                            }
                        }
                        
                        // Message Text Area (Clean Premium styling without native grey frame)
                        VStack(alignment: .leading, spacing: 6) {
                            HStack {
                                Text("Message")
                                    .font(.speakitCaption.weight(.semibold))
                                    .foregroundColor(Color.speakitTextPrimary)
                                
                                Spacer()
                                
                                let charCount = messageText.trimmingCharacters(in: .whitespacesAndNewlines).count
                                Text("\(charCount)/5000 (min 10)")
                                    .font(.speakitCaptionSmall.weight(.medium))
                                    .foregroundColor(charCount >= 10 ? Color.speakitTextTertiary : Color.speakitDestructive)
                            }
                            
                            ZStack(alignment: .topLeading) {
                                if messageText.isEmpty {
                                    Text("Type your message, issue details, or questions here...")
                                        .font(.speakitSecondary)
                                        .foregroundColor(Color.speakitTextTertiary)
                                        .padding(.horizontal, 14)
                                        .padding(.vertical, 12)
                                }
                                
                                TextEditor(text: $messageText)
                                    .scrollContentBackground(.hidden)
                                    .font(.speakitSecondary)
                                    .foregroundColor(Color.speakitTextPrimary)
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 8)
                            }
                            .frame(minHeight: 125)
                            .background(Color.speakitCard)
                            .cornerRadius(12)
                            .overlay(
                                RoundedRectangle(cornerRadius: 12)
                                    .stroke(Color.speakitBorder, lineWidth: 1)
                            )
                        }
                        
                        SpeakITButton(
                            title: isSubmitting ? "Sending..." : "Send Message",
                            style: .primary,
                            isLoading: isSubmitting,
                            isEnabled: isFormValid && !isSubmitting
                        ) {
                            submitInquiry()
                        }
                        .padding(.top, 4)
                    }
                    .padding(20)
                    .background(Color.speakitCardSurface)
                    .cornerRadius(20)
                    .overlay(
                        RoundedRectangle(cornerRadius: 20)
                            .stroke(Color.speakitBorder, lineWidth: 1)
                    )
                }
                .padding(.horizontal, SpeakITSpacing.screenMargin)
                .padding(.bottom, 36)
            }
            .background(Color.speakitScreenBackground.ignoresSafeArea())
            .navigationTitle("Contact Support")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") {
                        HapticManager.shared.selection()
                        dismiss()
                    }
                    .font(.speakitHeadline)
                    .foregroundColor(Color.speakitAccentText)
                }
            }
            .onAppear {
                prefillUserInfo()
            }
            .speakITToast(successMessage: $successBanner, errorMessage: $errorBanner, bottomPadding: 20)
        }
    }
    
    private func prefillUserInfo() {
        guard !hasPrefilled else { return }
        hasPrefilled = true
        if let user = appState.currentUser {
            if email.isEmpty {
                email = user.email
            }
            
            if firstName.isEmpty {
                let name = user.fullName.isEmpty ? user.username : user.fullName
                let parts = name.split(separator: " ")
                if parts.count >= 2 {
                    firstName = String(parts[0])
                    lastName = parts.dropFirst().joined(separator: " ")
                } else {
                    firstName = name
                }
            }
        }
    }
    
    private func openEmailApp(to: String, subject: String) {
        HapticManager.shared.medium()
        
        let encodedSubject = subject.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
        if let url = URL(string: "mailto:\(to)?subject=\(encodedSubject)") {
            openURL(url) { success in
                if !success {
                    UIPasteboard.general.string = to
                    showTemporarySuccess("\(to) copied to clipboard")
                }
            }
        }
    }
    
    private func contactChannelCard(icon: String, title: String, detail: String, actionTitle: String, action: @escaping () -> Void) -> some View {
        Button(action: {
            HapticManager.shared.medium()
            action()
        }) {
            HStack(spacing: 14) {
                ZStack {
                    Circle()
                        .fill(Color.speakitBadgeBackground)
                        .frame(width: 40, height: 40)
                    
                    Image(systemName: icon)
                        .font(.speakitHeadline)
                        .foregroundColor(Color.speakitAccentText)
                }
                
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.speakitSecondary.weight(.bold))
                        .foregroundColor(Color.speakitTextPrimary)
                    Text(detail)
                        .font(.speakitCaption)
                        .foregroundColor(Color.speakitTextSecondary)
                }
                
                Spacer()
                
                Text(actionTitle)
                    .font(.speakitCaption.weight(.semibold))
                    .foregroundColor(Color.speakitAccentText)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background(Color.speakitBadgeBackground)
                    .clipShape(Capsule())
            }
            .padding(14)
            .frame(minHeight: SpeakITSpacing.minTouchTarget)
            .background(Color.speakitCardSurface)
            .cornerRadius(16)
            .overlay(
                RoundedRectangle(cornerRadius: 16)
                    .stroke(Color.speakitBorder, lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
    }
    
    private func submitInquiry() {
        guard isFormValid else { return }
        
        HapticManager.shared.medium()
        
        isSubmitting = true
        clearBanners()
        
        let requestPayload = ContactSubmissionRequest(
            firstName: firstName.trimmingCharacters(in: .whitespacesAndNewlines),
            lastName: lastName.trimmingCharacters(in: .whitespacesAndNewlines),
            email: email.trimmingCharacters(in: .whitespacesAndNewlines),
            topic: selectedTopicKey,
            message: messageText.trimmingCharacters(in: .whitespacesAndNewlines),
            website: "" // Anti-bot honeypot left intentionally empty
        )
        
        let requestId = UUID().uuidString
        
        Task {
            do {
                let bodyData = try JSONEncoder().encode(requestPayload)
                let response: ContactSubmissionResponse = try await HTTPClient.shared.request(
                    .contact,
                    method: "POST",
                    body: bodyData,
                    headers: ["X-Request-ID": requestId]
                )
                
                await MainActor.run {
                    self.isSubmitting = false
                    self.messageText = ""
                    self.showTemporarySuccess(response.message.isEmpty ? "Your message has been received! Our support team will get back to you shortly." : response.message)
                    HapticManager.shared.success()
                }
            } catch {
                await MainActor.run {
                    self.isSubmitting = false
                    self.showTemporaryError(error.userFriendlyMessage)
                    HapticManager.shared.error()
                }
            }
        }
    }
    
    private func showTemporarySuccess(_ message: String) {
        dismissTimerTask?.cancel()
        if reduceMotion {
            self.successBanner = message
            self.errorBanner = nil
        } else {
            withAnimation {
                self.successBanner = message
                self.errorBanner = nil
            }
        }
        dismissTimerTask = Task {
            try? await Task.sleep(nanoseconds: 4_500_000_000) // 4.5 seconds auto-timeout
            await MainActor.run {
                if reduceMotion {
                    self.successBanner = nil
                } else {
                    withAnimation {
                        self.successBanner = nil
                    }
                }
            }
        }
    }
    
    private func showTemporaryError(_ message: String) {
        dismissTimerTask?.cancel()
        if reduceMotion {
            self.errorBanner = message
            self.successBanner = nil
        } else {
            withAnimation {
                self.errorBanner = message
                self.successBanner = nil
            }
        }
        dismissTimerTask = Task {
            try? await Task.sleep(nanoseconds: 4_500_000_000) // 4.5 seconds auto-timeout
            await MainActor.run {
                if reduceMotion {
                    self.errorBanner = nil
                } else {
                    withAnimation {
                        self.errorBanner = nil
                    }
                }
            }
        }
    }
    
    private func clearBanners() {
        dismissTimerTask?.cancel()
        if reduceMotion {
            self.successBanner = nil
            self.errorBanner = nil
        } else {
            withAnimation {
                self.successBanner = nil
                self.errorBanner = nil
            }
        }
    }
}

#Preview {
    ContactSupportSheet()
        .environment(AppState.shared)
}
