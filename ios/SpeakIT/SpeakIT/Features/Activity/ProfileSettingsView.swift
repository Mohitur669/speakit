//
//  ProfileSettingsView.swift
//  SpeakIT
//
//  Comprehensive Profile & Settings screen featuring a clean, modular menu architecture.
//  Account Settings organizes Profile Settings (Full Name, Username, Email) and Change Password.
//

import SwiftUI
import Combine

struct ProfileSettingsView: View {
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss
    
    enum ActiveSheet: Identifiable {
        case password
        case paywall
        case passwordPolicy
        case terms
        case privacy
        case about
        case contact
        case blog
        case billingHistory
        case deleteAccount
        
        var id: String {
            switch self {
            case .password: return "password"
            case .paywall: return "paywall"
            case .passwordPolicy: return "passwordPolicy"
            case .terms: return "terms"
            case .privacy: return "privacy"
            case .about: return "about"
            case .contact: return "contact"
            case .blog: return "blog"
            case .billingHistory: return "billingHistory"
            case .deleteAccount: return "deleteAccount"
            }
        }
    }
    
    // Sub-screens & Sheets
    @State private var activeSheet: ActiveSheet? = nil
    @State private var showSignOutAlert: Bool = false
    
    // Status & Feedback
    @State private var successMessage: String? = nil
    @State private var errorMessage: String? = nil
    
    // Preferences (Stored locally)
    @AppStorage("hapticsEnabled") private var hapticsEnabled: Bool = true
    @AppStorage("autoPlayPreview") private var autoPlayPreview: Bool = true
    
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                // Header Title
                Text("Profile Settings")
                    .font(.speakitTitleLarge)
                    .foregroundColor(Color.speakitTextPrimary)
                    .padding(.top, 8)
                
                // 1. User Identity Header Card
                userHeaderCard
                
                // 2. Subscription & Quota Card
                quotaCard
                
                // 3. Modular Menu Sections
                accountSettingsSection
                preferencesSection
                securityAndLegalSection
                dangerZoneSection
            }
            .padding(.horizontal, SpeakITSpacing.screenMargin)
            .padding(.bottom, 36)
        }
        .background(Color.speakitScreenBackground.ignoresSafeArea())
        .refreshable {
            await appState.loadCurrentUser()
        }
        .sheet(item: $activeSheet) { sheet in
            switch sheet {
            case .password:
                ChangePasswordSheet(onSuccess: {
                    successMessage = "Password changed successfully!"
                    errorMessage = nil
                })
            case .paywall:
                SubscriptionPaywallView()
            case .passwordPolicy:
                PasswordPolicySheet()
            case .terms:
                TermsOfServiceSheet()
            case .privacy:
                PrivacyPolicySheet()
            case .about:
                AboutSpeakITSheet()
            case .contact:
                ContactSupportSheet()
            case .blog:
                BlogUpdatesSheet()
            case .billingHistory:
                BillingHistorySheet()
                    .presentationDetents([.medium, .large])
                    .presentationDragIndicator(.visible)
                    .presentationBackground(Color.speakitScreenBackground)
            case .deleteAccount:
                DeleteAccountConfirmationSheet {
                    self.appState.logout()
                }
                .presentationDetents([.medium, .large])
                .presentationDragIndicator(.visible)
                .presentationBackground(Color.speakitScreenBackground)
            }
        }
        .alert("Sign Out", isPresented: $showSignOutAlert) {
            Button("Cancel", role: .cancel) {}
            Button("Sign Out", role: .destructive) {
                appState.logout()
            }
        } message: {
            Text("Are you sure you want to sign out of SpeakIT?")
        }
        .speakITToast(successMessage: $successMessage, errorMessage: $errorMessage, bottomPadding: 16)
    }
    
    // MARK: - 1. User Header Card
    @ViewBuilder
    private var userHeaderCard: some View {
        if let user = appState.currentUser {
            HStack(spacing: 14) {
                SpeakITAvatarView(
                    user: user,
                    size: 56,
                    isEditable: true,
                    onAvatarUpdated: { _ in
                        successMessage = "Profile photo updated successfully!"
                        errorMessage = nil
                    },
                    onAvatarDeleted: {
                        successMessage = "Profile photo removed."
                        errorMessage = nil
                    },
                    onError: { err in
                        errorMessage = err
                        successMessage = nil
                    }
                )
                
                VStack(alignment: .leading, spacing: 3) {
                    HStack(spacing: 6) {
                        Text(user.fullName.isEmpty ? user.username.capitalized : user.fullName)
                            .font(.speakitHeadline)
                            .foregroundColor(Color.speakitTextPrimary)
                            .lineLimit(1)
                            .truncationMode(.tail)
                            .minimumScaleFactor(0.8)
                        
                        if user.emailVerified {
                            Image(systemName: "checkmark.seal.fill")
                                .font(.speakitSecondary)
                                .foregroundColor(Color.speakitAccentText)
                                .accessibilityLabel("Verified email")
                        }
                    }
                    
                    Text("@\(user.username)")
                        .font(.speakitCaption.weight(.medium))
                        .foregroundColor(Color.speakitTextSecondary)
                        .lineLimit(1)
                        .truncationMode(.tail)
                    
                    Text(user.email)
                        .font(.speakitCaptionSmall)
                        .foregroundColor(Color.speakitTextTertiary)
                        .lineLimit(1)
                        .truncationMode(.tail)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(16)
            .background(Color.speakitCardSurface)
            .cornerRadius(16)
            .overlay(
                RoundedRectangle(cornerRadius: 16)
                    .stroke(Color.speakitBorder, lineWidth: 1)
            )
        } else {
            HStack(spacing: 12) {
                SpeakITAvatarView(user: nil, size: 56, isEditable: false)
                VStack(alignment: .leading, spacing: 4) {
                    Text("Account unavailable")
                        .font(.speakitHeadline)
                        .foregroundColor(Color.speakitTextPrimary)
                    Text("Pull down or tap Retry to refresh your profile.")
                        .font(.speakitCaption)
                        .foregroundColor(Color.speakitTextSecondary)
                }
                Spacer()
                Button("Retry") {
                    Task { await appState.loadCurrentUser() }
                }
                .font(.speakitCaption.weight(.semibold))
                .foregroundColor(Color.speakitAccentText)
                .frame(minWidth: SpeakITSpacing.minTouchTarget, minHeight: SpeakITSpacing.minTouchTarget)
            }
            .padding(16)
            .background(Color.speakitCardSurface)
            .cornerRadius(16)
            .overlay(
                RoundedRectangle(cornerRadius: 16)
                    .stroke(Color.speakitBorder, lineWidth: 1)
            )
        }
    }
    
    // MARK: - 2. Quota & Usage Card
    @ViewBuilder
    private var quotaCard: some View {
        if let user = appState.currentUser {
            VStack(alignment: .leading, spacing: 14) {
                HStack(alignment: .center) {
                    Text("Plan & Quota")
                        .font(.speakitSecondary.weight(.bold))
                        .foregroundColor(Color.speakitTextPrimary)
                    
                    Spacer()
                    
                    if user.isPlanExpired {
                        SpeakITQuotaBadge(
                            text: "\(user.planType.displayName) Expired",
                            foregroundColor: Color.speakitWarning,
                            backgroundColor: Color.speakitWarning.opacity(0.14)
                        )
                    } else {
                        SpeakITQuotaBadge(text: "\(user.planType.displayName) Plan")
                    }
                }
                
                let effectiveLimit = appState.effectiveCharacterLimit(for: user)
                let effectivePct = effectiveLimit > 0 ? min(1.0, Double(user.charactersUsed) / Double(effectiveLimit)) : 0
                
                ProgressView(value: effectivePct)
                    .progressViewStyle(.linear)
                    .tint(user.isPlanExpired ? Color.speakitWarning : Color.speakitPrimary)
                    .accessibilityLabel("Character quota used")
                    .accessibilityValue("\(Int(effectivePct * 100)) percent")
                
                HStack {
                    Text("\(user.charactersUsed.formatted()) / \(effectiveLimit.formatted()) chars")
                        .font(.speakitCaption.weight(.semibold))
                        .foregroundColor(Color.speakitTextPrimary)
                    
                    Spacer()
                    
                    Text("\(Int(effectivePct * 100))% used")
                        .font(.speakitCaption.weight(.bold))
                        .foregroundColor(Color.speakitAccentText)
                }
                
                // Subscription Validity Display
                if user.isPlanExpired {
                    HStack(spacing: 6) {
                        Image(systemName: "exclamationmark.triangle.fill")
                            .font(.speakitCaption)
                            .foregroundColor(Color.speakitWarning)
                        
                        if let expiry = user.formattedExpiry {
                            Text("Expired on \(expiry) • Free tier active")
                                .font(.speakitCaption.weight(.semibold))
                                .foregroundColor(Color.speakitWarning)
                        } else {
                            Text("Subscription expired • Free tier active")
                                .font(.speakitCaption.weight(.semibold))
                                .foregroundColor(Color.speakitWarning)
                        }
                        
                        Spacer()
                        
                        Button("Renew") {
                            HapticManager.shared.light()
                            activeSheet = .paywall
                        }
                        .font(.speakitCaption.weight(.bold))
                        .foregroundColor(Color.speakitAccentText)
                        .frame(minHeight: SpeakITSpacing.minTouchTarget)
                    }
                    .padding(.top, 2)
                } else if user.planType != .free, let expiry = user.formattedExpiry {
                    HStack(spacing: 6) {
                        Image(systemName: "checkmark.seal.fill")
                            .font(.speakitCaption)
                            .foregroundColor(Color.speakitSuccess)
                        
                        Text("Valid until \(expiry)")
                            .font(.speakitCaption.weight(.semibold))
                            .foregroundColor(Color.speakitSuccess)
                        
                        if user.expiresToday {
                            Text("• Expires today")
                                .font(.speakitCaptionSmall)
                                .foregroundColor(Color.speakitWarning)
                        } else if let days = user.daysRemaining {
                            Text("• \(days) \(days == 1 ? "day" : "days") remaining")
                                .font(.speakitCaptionSmall)
                                .foregroundColor(Color.speakitTextTertiary)
                        }
                    }
                    .padding(.top, 2)
                }
            }
            .padding(16)
            .background(Color.speakitCardSurface)
            .cornerRadius(16)
            .overlay(
                RoundedRectangle(cornerRadius: 16)
                    .stroke(Color.speakitBorder, lineWidth: 1)
            )
        }
    }
    
    // MARK: - 3. Account Settings Section (Profile Settings, Password & Plan)
    @ViewBuilder
    private var accountSettingsSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Account Settings")
                .font(.speakitCaption.weight(.bold))
                .foregroundColor(Color.speakitTextTertiary)
                .padding(.leading, 4)
            
            VStack(spacing: 0) {
                NavigationLink(destination: ProfileOptionsView()) {
                    HStack(spacing: 12) {
                        Image(systemName: "person.crop.circle")
                            .font(.speakitSecondary)
                            .foregroundColor(Color.speakitAccentText)
                            .frame(width: 24)
                        
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Personal Information")
                                .font(.speakitSecondary.weight(.semibold))
                                .foregroundColor(Color.speakitTextPrimary)
                            Text("Full name, username & email")
                                .font(.speakitCaptionSmall)
                                .foregroundColor(Color.speakitTextSecondary)
                                .lineLimit(1)
                                .truncationMode(.tail)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        
                        Image(systemName: "chevron.right")
                            .font(.speakitCaption.weight(.semibold))
                            .foregroundColor(Color.speakitTextTertiary)
                    }
                    .padding(14)
                    .frame(maxWidth: .infinity, minHeight: SpeakITSpacing.minTouchTarget, alignment: .leading)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                
                menuDivider
                
                menuItem(
                    title: "Change Password",
                    subtitle: "Protected with 2-Factor OTP verification",
                    icon: "lock.shield.fill",
                    action: { activeSheet = .password }
                )
                
                menuDivider
                
                menuItem(
                    title: "Manage Subscription",
                    subtitle: "Upgrade, downgrade, or cancel your plan",
                    icon: "crown.fill",
                    action: { activeSheet = .paywall }
                )
                
                menuDivider
                
                menuItem(
                    title: "Billing & Invoices",
                    subtitle: "View payment history and receipts",
                    icon: "creditcard.fill",
                    action: { activeSheet = .billingHistory }
                )
            }
            .background(Color.speakitCardSurface)
            .cornerRadius(16)
            .overlay(
                RoundedRectangle(cornerRadius: 16)
                    .stroke(Color.speakitBorder, lineWidth: 1)
            )
        }
    }
    
    // MARK: - 4. Preferences Section
    @ViewBuilder
    private var preferencesSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Preferences")
                .font(.speakitCaption.weight(.bold))
                .foregroundColor(Color.speakitTextTertiary)
                .padding(.leading, 4)
            
            VStack(spacing: 0) {
                Toggle(isOn: $hapticsEnabled) {
                    HStack(spacing: 12) {
                        Image(systemName: "iphone.radiowaves.left.and.right")
                            .foregroundColor(Color.speakitAccentText)
                            .frame(width: 24)
                        
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Haptic Feedback")
                                .font(.speakitSecondary.weight(.semibold))
                                .foregroundColor(Color.speakitTextPrimary)
                            Text("Vibrate on button taps and synthesis actions")
                                .font(.speakitCaptionSmall)
                                .foregroundColor(Color.speakitTextSecondary)
                        }
                    }
                }
                .padding(14)
                .frame(minHeight: SpeakITSpacing.minTouchTarget)
                
                menuDivider
                
                Toggle(isOn: $autoPlayPreview) {
                    HStack(spacing: 12) {
                        Image(systemName: "play.circle.fill")
                            .foregroundColor(Color.speakitAccentText)
                            .frame(width: 24)
                        
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Auto-Play Generations")
                                .font(.speakitSecondary.weight(.semibold))
                                .foregroundColor(Color.speakitTextPrimary)
                            Text("Play synthesized audio automatically on completion")
                                .font(.speakitCaptionSmall)
                                .foregroundColor(Color.speakitTextSecondary)
                        }
                    }
                }
                .padding(14)
                .frame(minHeight: SpeakITSpacing.minTouchTarget)
            }
            .background(Color.speakitCardSurface)
            .cornerRadius(16)
            .overlay(
                RoundedRectangle(cornerRadius: 16)
                    .stroke(Color.speakitBorder, lineWidth: 1)
            )
        }
    }
    
    // MARK: - 5. Legal & Company Section
    @ViewBuilder
    private var securityAndLegalSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Legal & Company")
                .font(.speakitCaption.weight(.bold))
                .foregroundColor(Color.speakitTextTertiary)
                .padding(.leading, 4)
            
            VStack(spacing: 0) {
                menuItem(
                    title: "Password Security Policy",
                    subtitle: "View complexity rules and safety standards",
                    icon: "shield.lefthalf.filled",
                    action: { activeSheet = .passwordPolicy }
                )
                
                menuDivider
                
                menuItem(
                    title: "Terms of Service",
                    subtitle: "Usage rights, licensing & account terms",
                    icon: "doc.text.fill",
                    action: { activeSheet = .terms }
                )
                
                menuDivider
                
                menuItem(
                    title: "Privacy Policy",
                    subtitle: "Data encryption, audio retention & cookies",
                    icon: "lock.shield.fill",
                    action: { activeSheet = .privacy }
                )
                
                menuDivider
                
                menuItem(
                    title: "About SpeakIT",
                    subtitle: "Platform vision, technology & mission",
                    icon: "info.circle.fill",
                    action: { activeSheet = .about }
                )
                
                menuDivider
                
                menuItem(
                    title: "Contact Support",
                    subtitle: "Customer service, inquiries & bug reports",
                    icon: "envelope.fill",
                    action: { activeSheet = .contact }
                )
                
                menuDivider
                
                menuItem(
                    title: "Blog & Updates",
                    subtitle: "Release notes, voice tutorials & guides",
                    icon: "newspaper.fill",
                    action: { activeSheet = .blog }
                )
            }
            .background(Color.speakitCardSurface)
            .cornerRadius(16)
            .overlay(
                RoundedRectangle(cornerRadius: 16)
                    .stroke(Color.speakitBorder, lineWidth: 1)
            )
        }
    }
    
    // MARK: - 6. Danger Zone Section
    @ViewBuilder
    private var dangerZoneSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Account Sessions")
                .font(.speakitCaption.weight(.bold))
                .foregroundColor(Color.speakitTextTertiary)
                .padding(.leading, 4)
            
            VStack(spacing: 0) {
                Button(action: {
                    HapticManager.shared.warning()
                    showSignOutAlert = true
                }) {
                    HStack(spacing: 12) {
                        Image(systemName: "rectangle.portrait.and.arrow.right")
                            .font(.speakitSecondary)
                            .foregroundColor(Color.speakitDestructive)
                            .frame(width: 24)
                        
                        Text("Sign Out")
                            .font(.speakitSecondary.weight(.semibold))
                            .foregroundColor(Color.speakitDestructive)
                        
                        Spacer()
                    }
                    .padding(14)
                    .frame(maxWidth: .infinity, minHeight: SpeakITSpacing.minTouchTarget, alignment: .leading)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                
                menuDivider
                
                Button(action: {
                    HapticManager.shared.warning()
                    activeSheet = .deleteAccount
                }) {
                    HStack(spacing: 12) {
                        Image(systemName: "trash.fill")
                            .font(.speakitSecondary)
                            .foregroundColor(Color.speakitDestructive)
                            .frame(width: 24)
                        
                        Text("Delete Account Permanently")
                            .font(.speakitSecondary.weight(.semibold))
                            .foregroundColor(Color.speakitDestructive)
                        
                        Spacer()
                    }
                    .padding(14)
                    .frame(maxWidth: .infinity, minHeight: SpeakITSpacing.minTouchTarget, alignment: .leading)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }
            .background(Color.speakitCardSurface)
            .cornerRadius(16)
            .overlay(
                RoundedRectangle(cornerRadius: 16)
                    .stroke(Color.speakitBorder, lineWidth: 1)
            )
        }
    }
    
    // MARK: - Helper Views & Actions
    @ViewBuilder
    private func menuItem(
        title: String,
        subtitle: String,
        icon: String,
        iconColor: Color = Color.speakitAccentText,
        badgeText: String? = nil,
        trailingIcon: String = "chevron.right",
        action: @escaping () -> Void
    ) -> some View {
        Button(action: {
            HapticManager.shared.selection()
            action()
        }) {
            HStack(spacing: 12) {
                Image(systemName: icon)
                    .font(.speakitSecondary)
                    .foregroundColor(iconColor)
                    .frame(width: 24)
                
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.speakitSecondary.weight(.semibold))
                        .foregroundColor(Color.speakitTextPrimary)
                    Text(subtitle)
                        .font(.speakitCaptionSmall)
                        .foregroundColor(Color.speakitTextSecondary)
                        .lineLimit(1)
                        .truncationMode(.tail)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                
                if let badgeText = badgeText {
                    SpeakITQuotaBadge(text: badgeText)
                }
                
                Image(systemName: trailingIcon)
                    .font(.speakitCaption.weight(.semibold))
                    .foregroundColor(Color.speakitTextTertiary)
            }
            .padding(14)
            .frame(maxWidth: .infinity, minHeight: SpeakITSpacing.minTouchTarget, alignment: .leading)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
    
    private var menuDivider: some View {
        Rectangle()
            .fill(Color.speakitDivider)
            .frame(height: 0.5)
            .padding(.leading, 50)
    }
    
    private struct DeleteAccountPayload: Encodable {
        let password: String
    }

    static func encodeDeleteAccountBody(password: String) -> Data? {
        guard !password.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            return nil
        }
        return try? JSONEncoder().encode(DeleteAccountPayload(password: password))
    }
}

private struct DeleteAccountConfirmationSheet: View {
    @Environment(\.dismiss) private var dismiss
    var onDeleted: () -> Void

    @State private var password: String = ""
    @State private var isDeleting: Bool = false
    @State private var errorMessage: String? = nil

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    Text("This permanently removes your account, saved synthesis history, and usage quotas. This action cannot be undone.")
                        .font(.speakitSecondary)
                        .foregroundColor(Color.speakitTextSecondary)

                    VStack(alignment: .leading, spacing: 6) {
                        Text("Current password")
                            .font(.speakitCaption.weight(.semibold))
                            .foregroundColor(Color.speakitTextSecondary)

                        SpeakITTextField(
                            placeholder: "Enter current password",
                            text: $password,
                            icon: "lock.fill",
                            isSecure: true,
                            textContentType: .password
                        )
                    }

                    if let errorMessage {
                        Text(errorMessage)
                            .font(.speakitCaption)
                            .foregroundColor(Color.speakitDestructive)
                            .accessibilityAddTraits(.isStaticText)
                    }

                    SpeakITButton(
                        title: "Delete Account Permanently",
                        style: .destructive,
                        isLoading: isDeleting,
                        isEnabled: ProfileSettingsView.encodeDeleteAccountBody(password: password) != nil
                    ) {
                        submitDeletion()
                    }
                    .padding(.top, 4)
                }
                .padding(.horizontal, SpeakITSpacing.screenMargin)
                .padding(.top, 16)
                .padding(.bottom, 28)
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollDismissesKeyboard(.interactively)
            .background(Color.speakitScreenBackground)
            .navigationTitle("Delete Account")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") {
                        dismiss()
                    }
                    .disabled(isDeleting)
                }
            }
        }
    }

    private func submitDeletion() {
        guard let body = ProfileSettingsView.encodeDeleteAccountBody(password: password) else {
            errorMessage = "Please enter your current password to confirm account deletion."
            return
        }
        isDeleting = true
        errorMessage = nil

        Task {
            do {
                let _: EmptyResponse = try await HTTPClient.shared.request(.deleteAccount, method: "DELETE", body: body)
                await MainActor.run {
                    isDeleting = false
                    dismiss()
                    onDeleted()
                }
            } catch {
                await MainActor.run {
                    isDeleting = false
                    errorMessage = error.userFriendlyMessage
                }
            }
        }
    }
}

#Preview {
    ProfileSettingsView()
        .environment(AppState.shared)
}
