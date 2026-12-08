//
//  APIEndpoint.swift
//  SpeakIT
//
//  Backend API endpoints configuration.
//

import Foundation

enum APIEndpoint {
    /// The backend API URL resolved based on environment:
    /// - During Simulator testing: Defaults to `http://localhost:8080`, but fully configurable
    ///   via `IOS_SIMULATOR_BASE_URL` in `Local.xcconfig` or Xcode Scheme Environment Variables.
    /// - During Physical iPhone testing: Uses `IOS_API_BASE_URL` (from `Local.xcconfig`),
    ///   with fallback to `IOS_API_BASE_BACKUP_URL`.
    static let productionFallbackURL = "https://speakit-prod-api.mohitur.com"

    static var baseURL: String {
        #if targetEnvironment(simulator)
        // 1. Process environment variable (Xcode Scheme > Run > Arguments > Environment Variables)
        // Allows instant runtime override in Xcode without editing any files.
        if let envURL = ProcessInfo.processInfo.environment["IOS_SIMULATOR_BASE_URL"] ?? ProcessInfo.processInfo.environment["IOS_API_BASE_URL"],
           !envURL.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            return cleanURL(envURL)
        }
        
        // 2. Custom Simulator URL from Info.plist (configured via Local.xcconfig)
        if let plistSimURL = Bundle.main.object(forInfoDictionaryKey: "IOS_SIMULATOR_BASE_URL") as? String,
           !plistSimURL.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
           plistSimURL != "$(IOS_SIMULATOR_BASE_URL)" {
            return cleanURL(plistSimURL)
        }
        
        // 3. Default fallback for Simulator
        return "http://localhost:8080"
        #else
        #if DEBUG
        let isDebugBuild = true
        #else
        let isDebugBuild = false
        #endif
        return resolveDeviceBaseURL(
            plistURL: Bundle.main.object(forInfoDictionaryKey: "IOS_API_BASE_URL") as? String,
            envURL: ProcessInfo.processInfo.environment["IOS_API_BASE_URL"],
            plistBackupURL: Bundle.main.object(forInfoDictionaryKey: "IOS_API_BASE_BACKUP_URL") as? String,
            isDebugBuild: isDebugBuild
        )
        #endif
    }

    static func resolveDeviceBaseURL(
        plistURL: String?,
        envURL: String?,
        plistBackupURL: String?,
        isDebugBuild: Bool,
        onMissingDebugConfig: ((String) -> Void)? = nil
    ) -> String {
        for raw in [plistURL, envURL, plistBackupURL] {
            if let value = raw?.trimmingCharacters(in: .whitespacesAndNewlines),
               !value.isEmpty,
               !value.hasPrefix("$(") {
                let normalized = cleanURL(value)
                if !isDebugBuild && (normalized.contains("localhost") || normalized.contains("127.0.0.1")) {
                    continue
                }
                return normalized
            }
        }

        if isDebugBuild {
            let msg = "Missing IOS_API_BASE_URL / IOS_API_BASE_BACKUP_URL configuration for device build."
            if let onMissingDebugConfig {
                onMissingDebugConfig(msg)
            } else {
                assertionFailure(msg)
            }
        }
        return productionFallbackURL
    }
    
    /// Sanitizes the base URL by trimming whitespace, ensuring scheme prefix, and stripping trailing slashes.
    private static func cleanURL(_ urlString: String) -> String {
        var trimmed = urlString.trimmingCharacters(in: .whitespacesAndNewlines)
        if !trimmed.hasPrefix("http://") && !trimmed.hasPrefix("https://") {
            if trimmed.contains("localhost") || trimmed.hasPrefix("127.0.0.1") || trimmed.hasPrefix("192.168.") || trimmed.hasPrefix("10.") {
                trimmed = "http://" + trimmed
            } else {
                trimmed = "https://" + trimmed
            }
        }
        while trimmed.hasSuffix("/") {
            trimmed.removeLast()
        }
        return trimmed
    }
    
    // Auth
    case login
    case register
    case forgotPassword
    case resetPassword
    case verifyEmail
    case resendSignupOtp
    case wsTicket
    
    // Users
    case userProfile
    case requestProfileUpdate
    case updateProfile
    case updateFullName
    case updateUsername
    case updatePhoneNumber
    case requestEmailChangeOtp
    case updateEmail
    case requestPasswordChangeOtp
    case changePassword
    case resendProfileOtp
    case deleteAccount
    case uploadAvatar
    case deleteAvatar
    
    // TTS
    case voices
    case synthesize
    case usageAnalytics
    case analyzePdfDocument
    case submitTtsJob
    case getTtsJobStatus(jobId: String)
    
    // STT
    case transcribeLive
    case transcribeFile
    case translate
    case transliterate
    case saveLiveSession
    
    // History
    case history(page: Int, size: Int, type: String?)
    case historyAudio(id: Int64)
    case deleteHistory
    case clearAllHistory

    static func history(page: Int, size: Int) -> APIEndpoint {
        .history(page: page, size: size, type: nil)
    }
    
    // System Parameters
    case systemParametersBulk(names: [String])
    
    // Contact
    case contact
    
    // Billing & Payments
    case createPaymentOrder
    case verifyPayment
    case appleVerifyPurchase
    case downgradeToFree
    case downgradePlan(targetPlan: String)
    case cancelSubscription
    case prorationQuote(targetPlan: String, currency: String)
    case paymentHistory(page: Int, size: Int)
    
    var path: String {
        switch self {
        case .login:
            return "/api/auth/login"
        case .register:
            return "/api/auth/register"
        case .forgotPassword:
            return "/api/auth/forgot-password"
        case .resetPassword:
            return "/api/auth/reset-password"
        case .verifyEmail:
            return "/api/auth/verify-email"
        case .resendSignupOtp:
            return "/api/auth/resend-otp"
        case .wsTicket:
            return "/api/auth/ws-ticket"
        case .userProfile:
            return "/api/v1/users/me"
        case .requestProfileUpdate:
            return "/api/v1/users/profile/request-update"
        case .updateProfile:
            return "/api/v1/users/profile"
        case .updateFullName:
            return "/api/v1/users/full-name"
        case .updateUsername:
            return "/api/v1/users/username"
        case .updatePhoneNumber:
            return "/api/v1/users/phone-number"
        case .requestEmailChangeOtp:
            return "/api/v1/users/email/request-otp"
        case .updateEmail:
            return "/api/v1/users/email"
        case .requestPasswordChangeOtp:
            return "/api/v1/users/password/request-otp"
        case .changePassword:
            return "/api/v1/users/password"
        case .resendProfileOtp:
            return "/api/v1/users/me/resend-profile-otp"
        case .deleteAccount:
            return "/api/v1/users/me"
        case .uploadAvatar, .deleteAvatar:
            return "/api/v1/users/avatar"
        case .voices:
            return "/api/tts/voices"
        case .synthesize:
            return "/api/tts/synthesize"
        case .usageAnalytics:
            return "/api/tts/usage/analytics"
        case .analyzePdfDocument:
            return "/api/tts/documents/analyze"
        case .submitTtsJob:
            return "/api/tts/jobs"
        case .getTtsJobStatus(let jobId):
            return "/api/tts/jobs/\(jobId)"
        case .transcribeLive:
            return "/api/stt/transcribe-live"
        case .transcribeFile:
            return "/api/stt/transcribe"
        case .translate:
            return "/api/stt/translate"
        case .transliterate:
            return "/api/stt/transliterate"
        case .saveLiveSession:
            return "/api/stt/live/session"
        case .history(let page, let size, let type):
            if let type = type, !type.isEmpty {
                return "/api/history?page=\(page)&size=\(size)&type=\(type)"
            }
            return "/api/history?page=\(page)&size=\(size)"
        case .historyAudio(let id):
            return "/api/history/\(id)/audio"
        case .deleteHistory:
            return "/api/history/delete"
        case .clearAllHistory:
            return "/api/history/clear-all"
        case .systemParametersBulk(let names):
            let joined = names.joined(separator: ",")
            return "/api/system-parameters/bulk?names=\(joined)"
        case .contact:
            return "/api/contact"
        case .createPaymentOrder:
            return "/api/v1/payments/create-order"
        case .verifyPayment:
            return "/api/v1/payments/verify"
        case .appleVerifyPurchase:
            return "/api/v1/payments/apple/verify"
        case .downgradeToFree:
            return "/api/v1/payments/downgrade-free"
        case .downgradePlan(let targetPlan):
            return "/api/v1/payments/downgrade?targetPlan=\(targetPlan)"
        case .cancelSubscription:
            return "/api/v1/payments/cancel"
        case .prorationQuote(let targetPlan, let currency):
            return "/api/v1/payments/proration-quote?targetPlan=\(targetPlan)&currency=\(currency)"
        case .paymentHistory(let page, let size):
            return "/api/v1/payments/history?page=\(page)&size=\(size)"
        }
    }
    
    var url: URL? {
        URL(string: APIEndpoint.baseURL + path)
    }
}
