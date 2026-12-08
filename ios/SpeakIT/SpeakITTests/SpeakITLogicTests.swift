//
//  SpeakITLogicTests.swift
//  SpeakIT
//
//  Comprehensive test assertions verifying domain models, plan tier entitlements,
//  voice catalog categorizations, and API endpoint paths.
//

import Foundation
import UIKit
@testable import SpeakIT

public struct SpeakITLogicTests {
    
    @MainActor
    public static func runAllTests() async -> Bool {
        print("🧪 [TEST SUITE] Starting SpeakIT Native Suite Execution...")
        var passedCount = 0
        var failedCount = 0
        
        func assert(_ condition: @autoclosure () -> Bool, _ message: String) {
            if condition() {
                passedCount += 1
                print("  ✅ PASS: \(message)")
            } else {
                failedCount += 1
                print("  ❌ FAIL: \(message)")
            }
        }
        
        // MARK: - 1. PlanType & Entitlements Tests
        print("▶️ Testing PlanType & Entitlement Gating...")
        assert(PlanType.free < PlanType.pro, "PlanType hierarchy: free < pro")
        assert(PlanType.pro < PlanType.proPlus, "PlanType hierarchy: pro < proPlus")
        assert(PlanType.proPlus < PlanType.enterprise, "PlanType hierarchy: proPlus < enterprise")
        
        assert(PlanType.free.displayName == "Free", "Free plan displayName is Free")
        assert(PlanType.pro.displayName == "Pro", "Pro plan displayName is Pro")
        assert(PlanType.proPlus.displayName == "Pro Plus", "Pro Plus plan displayName is Pro Plus")
        assert(PlanType.enterprise.displayName == "Enterprise", "Enterprise plan displayName is Enterprise")
        
        assert(PlanType.free.monthlyQuota == 3_000, "Free plan quota is 3,000")
        assert(PlanType.pro.monthlyQuota == 5_000, "Pro plan quota is 5,000")
        assert(PlanType.proPlus.monthlyQuota == 10_000, "Pro Plus plan quota is 10,000")
        
        assert(!PlanType.free.allowsLiveSTT, "Free plan does not support live mic STT")
        assert(PlanType.pro.allowsLiveSTT, "Pro plan supports live mic STT")
        assert(PlanType.proPlus.allowsLiveSTT, "Pro Plus plan supports live mic STT")
        
        assert(!PlanType.free.allowsFileSTT, "Free plan does not support file STT")
        assert(PlanType.pro.allowsFileSTT, "Pro plan supports file STT")
        assert(PlanType.proPlus.allowsFileSTT, "Pro Plus plan supports file STT")
        
        assert(PlanType.free.characterLimitPerRequest == 100, "Free char limit per request is 100")
        assert(PlanType.pro.characterLimitPerRequest == 200, "Pro char limit per request is 200")
        assert(PlanType.proPlus.characterLimitPerRequest == 500, "Pro Plus char limit per request is 500")
        
        // MARK: - 2. User Domain Model Tests
        print("▶️ Testing User Domain Model & Quota Computations...")
        let sampleUser = User.sample
        assert(sampleUser.initials == "MS", "User initials for 'Mohit Sharma' should be 'MS'")
        assert(sampleUser.remainingCharacters == 5_000, "Remaining characters for sample user should be 5,000 (5,000 - 0)")
        assert(sampleUser.usagePercentage == 0.0, "Usage percentage should be 0.0")
        
        let singleNameUser = User(id: 2, username: "solo", email: "s@example.com", fullName: "Solo", role: "USER", planType: .free, status: "ACTIVE", characterLimit: 1000, charactersUsed: 0)
        assert(singleNameUser.initials == "S", "Single name user initials should be 'S'")
        
        let emptyNameUser = User(id: 3, username: "empty", email: "e@example.com", fullName: "", role: "USER", planType: .free, status: "ACTIVE", characterLimit: 1000, charactersUsed: 0)
        assert(emptyNameUser.initials == "U", "Empty name user initials should default to 'U'")
        
        let avatarUser = User(id: 4, username: "avatarUser", email: "a@example.com", fullName: "Avatar User", role: "USER", planType: .free, status: "ACTIVE", characterLimit: 1000, charactersUsed: 0, avatarUrl: "https://cdn.speakit.com/avatars/u_4.jpg")
        assert(avatarUser.avatarUrl == "https://cdn.speakit.com/avatars/u_4.jpg", "User avatarUrl preserves configured avatar URL")
        
        // MARK: - 3. Voice Catalog Categorization Tests
        print("▶️ Testing Voice Catalog Categorization & Gating...")
        let voices = Voice.samples
        assert(!voices.isEmpty, "Voice catalog samples are non-empty")
        
        let pollyVoices = voices.filter { $0.matchesCategory(.pollyNeural) }
        assert(pollyVoices.allSatisfy { $0.engine.lowercased() == "neural" || $0.engine.lowercased() == "standard" }, "All filtered Standard voices have neural or standard engine")
        
        let internationalVoices = voices.filter { $0.matchesCategory(.international) }
        assert(internationalVoices.allSatisfy { $0.engine.lowercased() == "elevenlabs" }, "All filtered International voices have elevenlabs engine")
        
        let indianVoices = voices.filter { $0.matchesCategory(.indian) }
        assert(indianVoices.allSatisfy { $0.engine.lowercased() == "sarvam" }, "All filtered Indian voices have sarvam engine")
        
        if let aditi = voices.first(where: { $0.name == "Aditi" }) {
            assert(aditi.requiresPlan == .proPlus, "Aditi voice requires Pro Plus plan")
        }
        if let joanna = voices.first(where: { $0.name == "Joanna" }) {
            assert(joanna.requiresPlan == .free, "Joanna voice is free tier standard voice")
        }
        
        // MARK: - 4. API Endpoints Path Tests
        print("▶️ Testing API Endpoints Construction...")
        assert(APIEndpoint.login.path == "/api/auth/login", "Login endpoint matches contract (/api/auth/login)")
        assert(APIEndpoint.forgotPassword.path == "/api/auth/forgot-password", "Forgot password endpoint matches contract (/api/auth/forgot-password)")
        assert(APIEndpoint.resetPassword.path == "/api/auth/reset-password", "Reset password endpoint matches contract (/api/auth/reset-password)")
        assert(APIEndpoint.requestProfileUpdate.path == "/api/v1/users/profile/request-update", "Request profile update endpoint matches contract (/api/v1/users/profile/request-update)")
        assert(APIEndpoint.requestPasswordChangeOtp.path == "/api/v1/users/password/request-otp", "Request password change OTP matches contract (/api/v1/users/password/request-otp)")
        assert(APIEndpoint.updateProfile.path == "/api/v1/users/profile", "Update profile endpoint matches contract (/api/v1/users/profile)")
        assert(APIEndpoint.updateFullName.path == "/api/v1/users/full-name", "Update full name endpoint matches contract (/api/v1/users/full-name)")
        assert(APIEndpoint.updateUsername.path == "/api/v1/users/username", "Update username endpoint matches contract (/api/v1/users/username)")
        assert(APIEndpoint.requestEmailChangeOtp.path == "/api/v1/users/email/request-otp", "Request email change OTP matches contract (/api/v1/users/email/request-otp)")
        assert(APIEndpoint.updateEmail.path == "/api/v1/users/email", "Update email endpoint matches contract (/api/v1/users/email)")
        assert(APIEndpoint.changePassword.path == "/api/v1/users/password", "Change password endpoint matches contract (/api/v1/users/password)")
        assert(APIEndpoint.synthesize.path == "/api/tts/synthesize", "TTS synthesize endpoint matches contract (/api/tts/synthesize)")
        assert(APIEndpoint.voices.path == "/api/tts/voices", "TTS voices endpoint matches contract (/api/tts/voices)")
        assert(APIEndpoint.transcribeLive.path == "/api/stt/transcribe-live", "STT live endpoint matches contract (/api/stt/transcribe-live)")
        assert(APIEndpoint.transcribeFile.path == "/api/stt/transcribe", "STT file endpoint matches contract (/api/stt/transcribe)")
        assert(APIEndpoint.transliterate.path == "/api/stt/transliterate", "STT transliterate endpoint matches contract (/api/stt/transliterate)")
        assert(APIEndpoint.history(page: 0, size: 5).path == "/api/history?page=0&size=5", "History endpoint matches paginated contract (/api/history?page=0&size=5)")
        assert(APIEndpoint.history(page: 0, size: 10).path == "/api/history?page=0&size=10", "History endpoint matches paginated contract (/api/history?page=0&size=10)")
        assert(APIEndpoint.history(page: 0, size: 20).path == "/api/history?page=0&size=20", "History endpoint matches paginated contract (/api/history?page=0&size=20)")
        assert(APIEndpoint.history(page: 0, size: 5, type: "TTS").path == "/api/history?page=0&size=5&type=TTS", "History endpoint matches TTS filter contract (/api/history?page=0&size=5&type=TTS)")
        assert(APIEndpoint.history(page: 0, size: 5, type: "STT").path == "/api/history?page=0&size=5&type=STT", "History endpoint matches STT filter contract (/api/history?page=0&size=5&type=STT)")
        assert(APIEndpoint.clearAllHistory.path == "/api/history/clear-all", "Clear all history endpoint matches contract (/api/history/clear-all)")
        assert(APIEndpoint.deleteHistory.path == "/api/history/delete", "Delete history endpoint matches contract (/api/history/delete)")
        assert(APIEndpoint.historyAudio(id: 42).path == "/api/history/42/audio", "History audio streaming endpoint matches contract (/api/history/42/audio)")
        assert(APIEndpoint.deleteAccount.path == "/api/v1/users/me", "Account deletion endpoint matches contract (/api/v1/users/me)")
        assert(APIEndpoint.uploadAvatar.path == "/api/v1/users/avatar", "Upload avatar endpoint matches contract (/api/v1/users/avatar)")
        assert(APIEndpoint.deleteAvatar.path == "/api/v1/users/avatar", "Delete avatar endpoint matches contract (/api/v1/users/avatar)")
        
        let itemWithSnippetOnly = HistoryItem(id: 101, textSnippet: "Snippet Only")
        assert(itemWithSnippetOnly.displayText == "Snippet Only", "HistoryItem displayText returns snippet when fullText is nil")
        assert(itemWithSnippetOnly.audioUrl == nil, "HistoryItem audioUrl defaults to nil")
        let itemWithAudioUrl = HistoryItem(id: 103, textSnippet: "Snippet", audioUrl: "https://cdn.speakit.com/audio/sample.mp3")
        assert(itemWithAudioUrl.audioUrl == "https://cdn.speakit.com/audio/sample.mp3", "HistoryItem preserves remote audioUrl")
        let itemWithFullText = HistoryItem(id: 102, textSnippet: "Snippet", fullText: "This is the complete and full transcript")
        assert(itemWithFullText.displayText == "This is the complete and full transcript", "HistoryItem displayText returns fullText when available")
        
        // MARK: - 5. Transcription Result & Language Resolution Tests
        print("▶️ Testing Transcription Result & Language Resolution...")
        let sampleResult = TranscriptionResult.sample
        assert(sampleResult.wordCount == 39, "Sample transcription result word count matches design pack (39 words)")
        assert(sampleResult.durationSeconds == 12, "Sample transcription result duration is 12 seconds")
        assert(sampleResult.formattedDuration == "12 sec", "12 seconds duration formats to '12 sec'")
        
        let longerResult = TranscriptionResult(text: "Test", language: "hi-IN", durationSeconds: 75, wordCount: 1, timestamp: "Now")
        assert(longerResult.formattedDuration == "1 min 15 sec", "75 seconds duration formats to '1 min 15 sec'")
        assert(longerResult.displayLanguage == "Hindi", "Language code 'hi-IN' resolves to human-readable 'Hindi'")
        assert(LanguageHelper.displayName(for: "en") == "English", "Language code 'en' resolves to 'English'")
        assert(LanguageHelper.displayName(for: "ta-IN") == "Tamil", "Language code 'ta-IN' resolves to 'Tamil'")
        assert(LanguageHelper.displayName(for: "bn") == "Bengali", "Language code 'bn' resolves to 'Bengali'")
        
        // MARK: - 6. User Profile Decoding & TabBar Rendering Tests
        print("▶️ Testing User Profile Decoding & TabBar Avatar Rendering...")
        let jsonString = """
        {"token":"test-token","username":"testuser","fullName":"Test User","email":"testuser@example.com","phoneNumber":null,"avatarUrl":null,"role":"ROLE_USER","planType":"PRO_PLUS","subscriptionStatus":"ACTIVE","planExpiry":"2026-11-03T16:18:16.688424","sessionVersion":6,"sessionDurationMs":7200000,"idleTimeoutMs":300000,"emailVerified":true,"characterLimit":15000,"charactersUsed":494,"dailyCount":0,"dailyLimit":-1,"avatarDailyLimit":20,"avatarChangeCount":0}
        """
        do {
            let decodedUser = try JSONDecoder().decode(User.self, from: jsonString.data(using: .utf8)!)
            assert(decodedUser.username == "testuser", "Decoded username is testuser")
            assert(decodedUser.fullName == "Test User", "Decoded fullName is Test User")
            assert(decodedUser.initials == "TU", "Decoded initials are TU")
            assert(decodedUser.planType == .proPlus, "Decoded planType is PRO_PLUS")
            assert(decodedUser.planExpiry != nil, "Decoded planExpiry is non-nil")
            assert(decodedUser.formattedExpiry != nil, "Decoded formattedExpiry is non-nil")

            // Fractional second variations from Jackson ISO_LOCAL_DATE_TIME
            assert(User.parseDate("2026-11-03T16:18:16.5") != nil, "Parses 1-digit fractional seconds")
            assert(User.parseDate("2026-11-03T16:18:16.123") != nil, "Parses 3-digit fractional seconds")
            assert(User.parseDate("2026-11-03T16:18:16") != nil, "Parses LocalDateTime without fractional seconds")

            // Expired plan recognition
            let pastDate = Calendar.current.date(byAdding: .day, value: -3, to: Date())!
            let expiredUser = User(
                username: "expired",
                email: "expired@example.com",
                planType: .proPlus,
                subscriptionStatus: "ACTIVE",
                planExpiry: pastDate,
                characterLimit: 10_000,
                charactersUsed: 400
            )
            assert(!expiredUser.isSubscriptionActive, "Expired planDate sets isSubscriptionActive to false")
            assert(expiredUser.isPlanExpired, "Expired planDate sets isPlanExpired to true")
            assert(expiredUser.effectivePlanType == .free, "Expired paid user falls back to free effectivePlanType")
            assert(expiredUser.daysRemaining == 0, "Expired plan reports 0 daysRemaining")
            assert(expiredUser.effectiveCharacterLimit(freeLimit: 3000) == 3000, "Expired paid user uses free limit")

            let suspendedUser = User(
                username: "suspended",
                email: "suspended@example.com",
                planType: .pro,
                subscriptionStatus: "EXPIRED",
                planExpiry: Calendar.current.date(byAdding: .day, value: 5, to: Date())
            )
            assert(suspendedUser.isPlanExpired, "EXPIRED subscriptionStatus sets isPlanExpired to true")
            assert(suspendedUser.effectivePlanType == .free, "EXPIRED status falls back to free effectivePlanType")
            
            let unselectedImage = TabBarAvatarRenderer.render(image: nil, initials: decodedUser.initials, isSelected: false)
            assert(unselectedImage.size.width == 25, "TabBar unselected avatar rendered with width 25")
            
            let selectedImage = TabBarAvatarRenderer.render(image: nil, initials: decodedUser.initials, isSelected: true)
            assert(selectedImage.size.width == 25, "TabBar selected avatar rendered with width 25")
            
            let cachedUnselected = TabBarAvatarRenderer.render(image: nil, initials: decodedUser.initials, isSelected: false)
            assert(cachedUnselected === unselectedImage, "TabBar unselected avatar retrieved instantaneously from memory cache")
            
            let cachedSelected = TabBarAvatarRenderer.render(image: nil, initials: decodedUser.initials, isSelected: true)
            assert(cachedSelected === selectedImage, "TabBar selected avatar retrieved instantaneously from memory cache")
        } catch {
            assert(false, "Failed to decode User JSON: \(error)")
        }
        
        // MARK: - 7. Authentication State & Profile Verification Tests
        print("▶️ Testing Authentication State & Profile Verification...")
        do {
            let testUser = User(
                username: "testuser",
                email: "testuser@example.com",
                role: "ROLE_USER",
                planType: .proPlus,
                characterLimit: 15000,
                charactersUsed: 494,
                phoneNumber: nil
            )
            AppState.shared.login(token: "test-auth-token-123", user: testUser)
            
            assert(AppState.shared.currentUser?.username == "testuser", "currentUser successfully logged in and updated to testuser")
            assert(AppState.shared.currentUser?.planType == .proPlus, "testuser has active PRO_PLUS plan")
            assert(AppState.shared.isAuthenticated, "AppState isAuthenticated is true")

            let overQuotaUser = User(
                username: "overquota",
                email: "over@example.com",
                planType: .proPlus,
                subscriptionStatus: "ACTIVE",
                planExpiry: Calendar.current.date(byAdding: .day, value: 30, to: Date()),
                characterLimit: 15_000,
                charactersUsed: 82_428
            )
            assert(AppState.shared.effectiveRemainingCharacters(for: overQuotaUser) == 0, "Over-quota user reports 0 remaining")
            assert(AppState.shared.isMonthlyQuotaExceeded(for: overQuotaUser, incomingChars: 10), "Over-quota user is blocked")
            assert(!AppState.shared.isMonthlyQuotaExceeded(for: testUser, incomingChars: 500), "Within-quota user is allowed")
            assert(AppState.shared.isMonthlyQuotaExceeded(for: testUser, incomingChars: 15_000), "Request exceeding remaining monthly quota is blocked")
        }
        
        // MARK: - 8. Observability & Usage Analytics Tests
        print("▶️ Testing Observability & Usage Analytics Model...")
        let sampleAnalytics = UsageAnalytics.sample
        assert(sampleAnalytics.plan == "PRO", "UsageAnalytics plan is PRO")
        assert(sampleAnalytics.charactersUsed == 12_400, "UsageAnalytics charactersUsed matches sample")
        assert(sampleAnalytics.charactersRemaining == 37_600, "UsageAnalytics charactersRemaining matches sample")
        assert(sampleAnalytics.burnRatePerDay == 413.3, "UsageAnalytics burnRate matches sample")
        
        // MARK: - 9. Document Analysis & Long-Form Job Models Tests
        print("▶️ Testing Document Analysis & Long-Form Job Models...")
        let docAnalysis = DocumentAnalysisResponse(
            documentToken: "tok-test-456",
            fileName: "whitepaper.pdf",
            fileSizeBytes: 2_048_000,
            pageCount: 15,
            wordCount: 4_500,
            characterCount: 28_000,
            estimatedDurationSeconds: 1800,
            estimatedDurationFormatted: "30m",
            validationStatus: "READY"
        )
        assert(docAnalysis.documentToken == "tok-test-456", "DocumentAnalysisResponse preserves token")
        assert(docAnalysis.pageCount == 15, "DocumentAnalysisResponse page count is 15")
        assert(docAnalysis.wordCount == 4_500, "DocumentAnalysisResponse word count is 4,500")
        assert(docAnalysis.validationStatus == "READY", "DocumentAnalysisResponse validation status is READY")
        
        let job = LongFormJobStatus(
            jobId: "job-999",
            status: "PROCESSING",
            progressPercent: 45,
            totalChunks: 10,
            completedChunks: 4,
            sourceFileName: "whitepaper.pdf"
        )
        assert(job.isProcessing, "LongFormJobStatus with PROCESSING isProcessing is true")
        assert(!job.isComplete, "LongFormJobStatus with PROCESSING isComplete is false")
        
        let completedJob = LongFormJobStatus(
            jobId: "job-999",
            status: "COMPLETED",
            progressPercent: 100,
            totalChunks: 10,
            completedChunks: 10,
            audioUrl: "https://r2.speakit.com/audio/book.mp3"
        )
        assert(completedJob.isComplete, "LongFormJobStatus with COMPLETED isComplete is true")
        assert(!completedJob.isProcessing, "LongFormJobStatus with COMPLETED isProcessing is false")
        assert(completedJob.audioUrl != nil, "LongFormJobStatus audioUrl is present")
        
        assert(APIEndpoint.analyzePdfDocument.path == "/api/tts/documents/analyze", "analyzePdfDocument path matches /api/tts/documents/analyze")
        assert(APIEndpoint.submitTtsJob.path == "/api/tts/jobs", "submitTtsJob path matches /api/tts/jobs")
        assert(APIEndpoint.getTtsJobStatus(jobId: "abc").path == "/api/tts/jobs/abc", "getTtsJobStatus path matches /api/tts/jobs/abc")

        // MARK: - 10. StoreKit Transaction Listener Sync Ordering Tests
        print("▶️ Testing StoreKit Transaction Listener Sync Before Finish...")
        var callOrder: [String] = []
        let syncedOk = await StoreKitService.processVerifiedTransaction(
            syncBackend: {
                callOrder.append("sync")
            },
            finishTransaction: {
                callOrder.append("finish")
            }
        )
        assert(syncedOk, "StoreKit processVerifiedTransaction returns true when backend sync succeeds")
        assert(callOrder == ["sync", "finish"], "StoreKit syncs backend BEFORE calling transaction.finish()")

        var finishCalledOnError = false
        let syncedFailed = await StoreKitService.processVerifiedTransaction(
            syncBackend: {
                throw URLError(.notConnectedToInternet)
            },
            finishTransaction: {
                finishCalledOnError = true
            }
        )
        assert(!syncedFailed, "StoreKit processVerifiedTransaction returns false when backend sync throws")
        assert(!finishCalledOnError, "StoreKit leaves transaction unfinished when backend sync fails so StoreKit retries")
        
        print("\n==========================================")
        print("🏁 [TEST SUITE SUMMARY]: \(passedCount) Passed, \(failedCount) Failed")
        print("==========================================\n")
        
        return failedCount == 0
    }
}
