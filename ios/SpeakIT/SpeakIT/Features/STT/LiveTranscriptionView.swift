//
//  LiveTranscriptionView.swift
//  SpeakIT
//
//  Live real-time speech transcription, translation & Face-to-Face Conversation (Option 3 in iOS Navigation).
//  Features dynamic audio waveform visualizer, continuous caption streaming,
//  Face-to-Face two-person interpreter mode, plan gating, and instant session export.
//

import SwiftUI
import AVFoundation

enum LiveStudioMode: String, CaseIterable, Identifiable {
    case conversation = "Face-to-Face"
    case solo = "Solo Dictation"
    
    var id: String { rawValue }
}

enum SpeakerSide: String {
    case personA = "Speaker 1"
    case personB = "Speaker 2"
}

enum SpeakerGender: String, CaseIterable, Identifiable, Codable {
    case female = "Female"
    case male = "Male"
    
    var id: String { rawValue }
    
    var avGender: AVSpeechSynthesisVoiceGender {
        switch self {
        case .female: return .female
        case .male: return .male
        }
    }
}

struct ConversationBubble: Identifiable {
    let id = UUID()
    let speakerSide: SpeakerSide
    let speakerName: String
    let speakerLanguage: String
    let targetLanguage: String
    let originalText: String
    var translatedText: String
    var isTranslating: Bool = false
    var translationError: String? = nil
    var speakerGender: SpeakerGender = .female
    var speakerVoiceIdentifier: String? = nil
    let timestamp: Date = Date()
}

final class LocalSpeechSpeaker: NSObject, AVSpeechSynthesizerDelegate {
    static let shared = LocalSpeechSpeaker()
    private let synthesizer = AVSpeechSynthesizer()
    
    override private init() {
        super.init()
        synthesizer.delegate = self
    }
    
    /// Returns voices that directly match the requested language and preferred gender.
    static func matchingVoices(for languageCode: String, gender: SpeakerGender) -> [AVSpeechSynthesisVoice] {
        let bcp47 = languageCode == "auto" ? "en-US" : languageCode
        let prefix = bcp47.split(separator: "-").first.map(String.init) ?? bcp47
        let allVoices = AVSpeechSynthesisVoice.speechVoices()
        
        let exactMatches = allVoices.filter { $0.language.caseInsensitiveCompare(bcp47) == .orderedSame }
        let prefixMatches = allVoices.filter {
            $0.language.lowercased().hasPrefix(prefix.lowercased()) &&
            $0.language.caseInsensitiveCompare(bcp47) != .orderedSame
        }
        return (exactMatches + prefixMatches).filter { $0.gender == gender.avGender }
    }
    
    /// Returns accessible regional and standard system voices matching the preferred gender
    /// (e.g. Indian English Rishi, Daniel, Fred for Male; Lekha, Vani, Geeta, Soumya, Piya, Samantha, Karen for Female).
    static func allAvailableVoices(for gender: SpeakerGender) -> [AVSpeechSynthesisVoice] {
        let allVoices = AVSpeechSynthesisVoice.speechVoices()
        let matchingGender = allVoices.filter { $0.gender == gender.avGender }
        
        // Prioritize Indian regional voices, Indian English, and major English accents
        let prioritizedLanguages: [String] = [
            "en-IN", "hi-IN", "ta-IN", "te-IN", "kn-IN", "bn-IN",
            "en-US", "en-GB", "en-AU", "en-IE", "en-ZA"
        ]
        
        return matchingGender.sorted { v1, v2 in
            let idx1 = prioritizedLanguages.firstIndex(where: { v1.language.caseInsensitiveCompare($0) == .orderedSame }) ?? 999
            let idx2 = prioritizedLanguages.firstIndex(where: { v2.language.caseInsensitiveCompare($0) == .orderedSame }) ?? 999
            if idx1 != idx2 { return idx1 < idx2 }
            return v1.name < v2.name
        }
    }

    /// Clean, readable subtitle displaying language name and gender for dropdown rows
    static func voiceSubtitle(for voice: AVSpeechSynthesisVoice) -> String {
        let langName: String
        switch voice.language.lowercased() {
        case "hi-in": langName = "Hindi"
        case "en-in": langName = "Indian English"
        case "en-gb": langName = "UK English"
        case "en-us": langName = "US English"
        case "en-au": langName = "AU English"
        case "en-ie": langName = "Irish English"
        case "en-za": langName = "ZA English"
        case "ta-in": langName = "Tamil"
        case "te-in": langName = "Telugu"
        case "kn-in": langName = "Kannada"
        case "bn-in": langName = "Bengali"
        case "mr-in": langName = "Marathi"
        case "gu-in": langName = "Gujarati"
        default: langName = voice.language
        }
        let genderStr = voice.gender == .male ? "Male" : "Female"
        return "\(langName) • \(genderStr)"
    }
    
    static func availableVoices(for languageCode: String, gender: SpeakerGender? = nil) -> [AVSpeechSynthesisVoice] {
        guard let g = gender else {
            let bcp47 = languageCode == "auto" ? "en-US" : languageCode
            let prefix = bcp47.split(separator: "-").first.map(String.init) ?? bcp47
            return AVSpeechSynthesisVoice.speechVoices().filter {
                $0.language.lowercased().hasPrefix(prefix.lowercased())
            }
        }
        let matching = matchingVoices(for: languageCode, gender: g)
        if !matching.isEmpty {
            return matching
        }
        return allAvailableVoices(for: g)
    }

    func stop() {
        if synthesizer.isSpeaking {
            synthesizer.stopSpeaking(at: .immediate)
        }
    }
    
    func speak(
        text: String,
        languageCode: String = "en-US",
        gender: SpeakerGender = .female,
        voiceIdentifier: String? = nil
    ) {
        if synthesizer.isSpeaking {
            synthesizer.stopSpeaking(at: .immediate)
        }
        
        // Industry Standard (Apple Audio Session Guidelines for Live Speech):
        // 1. Force audio output to primary loudspeaker (bypassing the telephone earpiece receiver)
        // 2. Use .spokenAudio mode to apply speech-optimized dynamic range compression and loudness normalization
        // 3. Configure audio session asynchronously off the main thread to prevent UI hangs
        Task.detached(priority: .userInitiated) {
            let session = AVAudioSession.sharedInstance()
            do {
                try session.setCategory(
                    .playAndRecord,
                    mode: .spokenAudio,
                    options: [.defaultToSpeaker, .allowBluetooth, .allowBluetoothA2DP]
                )
                try session.overrideOutputAudioPort(.speaker)
                try session.setActive(true, options: .notifyOthersOnDeactivation)
            } catch {
                print("LocalSpeechSpeaker: Audio session routing failed: \(error)")
            }
        }
        
        let utterance = AVSpeechUtterance(string: text)
        utterance.rate = AVSpeechUtteranceDefaultSpeechRate
        utterance.volume = 1.0 // Full digital gain
        utterance.preUtteranceDelay = 0.04 // Prevents clipping initial phonemes on hardware DAC wake
        
        let (selectedVoice, pitch) = resolveVoice(languageCode: languageCode, gender: gender, voiceIdentifier: voiceIdentifier)
        utterance.voice = selectedVoice
        utterance.pitchMultiplier = pitch
        synthesizer.speak(utterance)
    }

    func testVoice(languageCode: String, gender: SpeakerGender, voiceIdentifier: String?) {
        let testPhrases: [String: String] = [
            "hi-IN": "नमस्ते, यह आपकी अनुवाद आवाज़ का नमूना है।",
            "en-IN": "Hello! This is a preview of your translation voice.",
            "en-US": "Hello! This is a preview of your translation voice.",
            "ta-IN": "வணக்கம்! இது உங்கள் குரலின் மாதிரியாகும்.",
            "te-IN": "నమస్కారం! ఇది మీ అనువాద స్వరం.",
            "bn-IN": "নমস্কার! এটি আপনার কণ্ঠস্বরের নমুনা।",
            "mr-IN": "नमस्कार! हा तुमच्या आवाजाचा नमुना आहे.",
            "gu-IN": "નમસ્તે! આ તમારા અવાજનો નમૂનો છે.",
            "kn-IN": "ನಮಸ್ಕಾರ! ಇದು ನಿಮ್ಮ ಧ್ವನಿಯ ಮಾದರಿಯಾಗಿದೆ.",
            "ml-IN": "നമസ്കാരം! ഇത് നിങ്ങളുടെ ശബ്ദത്തിന്റെ സാമ്പിളാണ്.",
            "pa-IN": "ਸਤਿ ਸ੍ਰੀ ਅਕਾਲ! ਇਹ ਤੁਹਾਡੀ ਅਵਾਜ਼ ਦਾ ਨਮੂਨਾ ਹੈ।",
            "or-IN": "ନମସ୍କାର! ଏହା ଆପଣଙ୍କ ସ୍ୱରର ନମୁନା ଅଟେ।"
        ]
        
        let (resolvedVoice, _) = resolveVoice(languageCode: languageCode, gender: gender, voiceIdentifier: voiceIdentifier)
        let resolvedVoiceLang = resolvedVoice?.language ?? languageCode
        
        // Critical audio synthesis safety:
        // English voices (e.g. Rishi en-IN, Daniel en-GB, Fred en-US) choke and silently drop non-Latin scripts (Devanagari, Tamil, etc.).
        // If the voice speaking this test is an English voice while the session language is non-English,
        // use an English test phrase so the preview plays crisp, natural audio without failure.
        let phrase: String
        if resolvedVoiceLang.hasPrefix("en") && !languageCode.hasPrefix("en") {
            phrase = "Hello! This is a preview of your translation voice."
        } else {
            phrase = testPhrases[languageCode] ?? testPhrases[resolvedVoiceLang] ?? "Hello! This is a preview of your translation voice."
        }
        speak(text: phrase, languageCode: resolvedVoiceLang, gender: gender, voiceIdentifier: voiceIdentifier)
    }

    private func resolveVoice(
        languageCode: String,
        gender: SpeakerGender,
        voiceIdentifier: String?
    ) -> (AVSpeechSynthesisVoice?, Float) {
        let bcp47 = languageCode == "auto" ? "en-US" : languageCode
        let prefix = bcp47.split(separator: "-").first.map(String.init) ?? bcp47
        let allVoices = AVSpeechSynthesisVoice.speechVoices()

        // 1. If explicit voice was chosen by the user, honor it directly
        if let id = voiceIdentifier, id != "auto", !id.isEmpty,
           let explicitVoice = AVSpeechSynthesisVoice(identifier: id) {
            let pitch: Float
            if gender == .male && explicitVoice.gender == .female {
                pitch = 0.82
            } else if gender == .female && explicitVoice.gender == .male {
                pitch = 1.18
            } else {
                pitch = 1.0
            }
            return (explicitVoice, pitch)
        }
        
        // 2. Exact language match with preferred gender
        let exactMatches = allVoices.filter { $0.language.caseInsensitiveCompare(bcp47) == .orderedSame }
        if let match = exactMatches.first(where: { $0.gender == gender.avGender }) {
            return (match, 1.0)
        }
        
        // 3. Prefix language match with preferred gender
        let prefixMatches = allVoices.filter { $0.language.lowercased().hasPrefix(prefix.lowercased()) }
        if let match = prefixMatches.first(where: { $0.gender == gender.avGender }) {
            return (match, 1.0)
        }
        
        // 4. Regional fallback for Indic languages missing native voices
        var fallbackVoice: AVSpeechSynthesisVoice? = exactMatches.first ?? prefixMatches.first
        if fallbackVoice == nil {
            if bcp47 == "mr-IN" {
                // Marathi shares Devanagari script with Hindi Lekha
                fallbackVoice = allVoices.first(where: { $0.identifier.contains("Lekha") })
            }
        }
        
        if fallbackVoice == nil {
            // Fallback to preferred gender voice in Indian English or standard English
            let matchingGender = allVoices.filter { $0.gender == gender.avGender }
            fallbackVoice = matchingGender.first(where: { $0.language == "en-IN" })
                ?? matchingGender.first(where: { $0.language.hasPrefix("en") })
                ?? AVSpeechSynthesisVoice(language: bcp47)
                ?? AVSpeechSynthesisVoice(language: "en-US")
        }
        
        let pitch: Float
        if gender == .male && fallbackVoice?.gender != .male {
            pitch = 0.82 // Masculine pitch compensation when only female voice is installed
        } else if gender == .female && fallbackVoice?.gender == .male {
            pitch = 1.18 // Feminine pitch compensation when only male voice is installed
        } else {
            pitch = 1.0
        }
        return (fallbackVoice, pitch)
    }
}

struct LiveTranscriptionView: View {
    @Environment(AppState.self) private var appState
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var liveService = SarvamLiveSTTService()
    
    @State private var studioMode: LiveStudioMode = .conversation
    @State private var showClearConfirmation: Bool = false
    @State private var copiedToClipboard: Bool = false
    @State private var bannerMessage: String? = nil
    @State private var saveErrorMessage: String? = nil
    
    // Conversation Mode States & Editable Speaker Names
    @State private var isConversationSessionStarted: Bool = false
    @State private var sessionTitle: String = ""
    @State private var showNewSessionConfirmation: Bool = false
    
    @State private var speaker1Name: String = "Speaker 1"
    @State private var speaker2Name: String = "Speaker 2"
    @State private var editingSpeaker: SpeakerSide? = nil
    @State private var tempSpeakerName: String = ""
    @State private var showRenameAlert: Bool = false
    
    @State private var personALang: String = "hi-IN"
    @State private var personBLang: String = "en-IN"
    @State private var activeSpeaker: SpeakerSide? = nil
    @State private var conversationHistory: [ConversationBubble] = []
    @State private var swapRotation: Double = 0
    
    // Voice & Gender Filtration for Face-to-Face Mode (Matches Translate Voice Filtration)
    @State private var speaker1Gender: SpeakerGender = .female
    @State private var speaker2Gender: SpeakerGender = .male
    @State private var speaker1VoiceId: String? = nil
    @State private var speaker2VoiceId: String? = nil
    
    // Previous Sessions Hub & Duplicate Save Guard
    @State private var previousLiveSessions: [HistoryItem] = []
    @State private var isLoadingPreviousSessions: Bool = false
    @State private var previousSessionsError: String? = nil
    @State private var currentSessionId: Int64? = nil
    @State private var currentSessionUuid: String = UUID().uuidString
    @State private var lastPersistedTranscript: String? = nil
    @State private var isPersistingSession: Bool = false
    
    private let availableLanguages: [(code: String, name: String)] = [
        ("auto", "Auto (Detect)"),
        ("hi-IN", "Hindi"),
        ("en-IN", "English"),
        ("ta-IN", "Tamil"),
        ("te-IN", "Telugu"),
        ("bn-IN", "Bengali"),
        ("mr-IN", "Marathi"),
        ("gu-IN", "Gujarati"),
        ("kn-IN", "Kannada"),
        ("ml-IN", "Malayalam"),
        ("pa-IN", "Punjabi"),
        ("or-IN", "Odia")
    ]
    
    @State private var showVoiceBridge: Bool = false
    
    private var currentUserPlan: PlanType {
        appState.currentUser?.effectivePlanType ?? .free
    }
    
    var body: some View {
        VStack(spacing: 0) {
            // Header Row (Matches TTSStudioView and STTStudioView design language)
            HStack(alignment: .center) {
                Text("Live Studio")
                    .font(.speakitTitleLarge)
                    .foregroundColor(Color.speakitTextPrimary)
                
                Spacer()
                
                // Real-time Live Quota Badge (shown only when user quota is loaded)
                if let user = appState.currentUser {
                    let remaining = appState.effectiveRemainingCharacters(for: user)
                    SpeakITQuotaBadge(text: "\(remaining.formatted()) left")
                        .accessibilityIdentifier("live.quota")
                        .accessibilityLabel("\(remaining.formatted()) characters remaining")
                        .contentTransition(.numericText())
                        .animation(reduceMotion ? nil : .easeInOut(duration: 0.25), value: remaining)
                }
                
                // Voice Bridge entry point — pushes LiveVoiceBridgeView (gated by VOICE_BRIDGE_FLAG)
                if appState.isVoiceBridgeEnabled {
                    NavigationLink(destination: LiveVoiceBridgeView()) {
                        Image(systemName: "waveform.and.person.filled")
                            .font(.speakitHeadline)
                            .foregroundColor(Color.speakitAccentText)
                            .frame(width: SpeakITSpacing.minTouchTarget, height: SpeakITSpacing.minTouchTarget)
                            .contentShape(Rectangle())
                    }
                    .accessibilityLabel("Voice Bridge")
                }
                
                if canExport {
                    exportMenuButton
                }
            }
            .padding(.horizontal, SpeakITSpacing.screenMargin)
            .padding(.top, 8)
            .padding(.bottom, 12)
            
            // Top Mode Switcher: Face-to-Face vs Solo Dictation
            modeSwitcherBar
                .padding(.horizontal, SpeakITSpacing.screenMargin)
                .padding(.bottom, 10)
            
            if studioMode == .solo {
                // Header & Settings Strip for Solo
                soloHeaderControlsStrip
                    .padding(.horizontal, SpeakITSpacing.screenMargin)
                    .padding(.vertical, 6)
                
                // Real-time Audio Level Waveform
                liveWaveformVisualizer
                    .padding(.vertical, 4)
                
                // Live Captioning Area
                transcriptScrollArea
                
                // Bottom Dock with Big Record Button
                soloBottomDock
            } else {
                // Face-to-Face Two-Person Conversation Mode
                conversationView
            }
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
        .alert("Clear Live Session", isPresented: $showClearConfirmation) {
            Button("Cancel", role: .cancel) {}
            Button("Clear", role: .destructive) {
                let idToSave = currentSessionId
                let uuidToSave = currentSessionUuid
                let historyToSave = conversationHistory
                let titleToSave = resolvedSessionTitle
                persistCurrentSessionHistory(sessionId: idToSave, sessionUuid: uuidToSave, bubbles: historyToSave, explicitTitle: titleToSave)
                liveService.clearTranscript()
                withAnimation {
                    conversationHistory.removeAll()
                    currentSessionId = nil
                    currentSessionUuid = UUID().uuidString
                    lastPersistedTranscript = nil
                }
            }
        } message: {
            Text("Are you sure you want to clear the current live session history?")
        }
        .alert("Rename Speaker", isPresented: $showRenameAlert) {
            TextField("Speaker Name", text: $tempSpeakerName)
            Button("Cancel", role: .cancel) {}
            Button("Save") {
                let trimmed = tempSpeakerName.trimmingCharacters(in: .whitespacesAndNewlines)
                if editingSpeaker == .personA {
                    speaker1Name = trimmed.isEmpty ? "Speaker 1" : trimmed
                } else if editingSpeaker == .personB {
                    speaker2Name = trimmed.isEmpty ? "Speaker 2" : trimmed
                }
            }
        } message: {
            Text("Enter a custom name for this speaker.")
        }
        .alert("Start New Session?", isPresented: $showNewSessionConfirmation) {
            Button("Cancel", role: .cancel) {}
            Button("Save & Start New", role: .none) {
                let idToSave = currentSessionId
                let uuidToSave = currentSessionUuid
                let historyToSave = conversationHistory
                let titleToSave = resolvedSessionTitle
                persistCurrentSessionHistory(sessionId: idToSave, sessionUuid: uuidToSave, bubbles: historyToSave, explicitTitle: titleToSave)
                withAnimation {
                    conversationHistory.removeAll()
                    sessionTitle = ""
                    currentSessionId = nil
                    currentSessionUuid = UUID().uuidString
                    lastPersistedTranscript = nil
                    isConversationSessionStarted = false
                }
            }
        } message: {
            Text("Your current conversation will be saved to your Activity history logs.")
        }
        .speakITToast(message: $liveService.errorMessage, style: .error, bottomPadding: 90)
        .speakITToast(successMessage: $bannerMessage, errorMessage: $saveErrorMessage, bottomPadding: 90)
        .onAppear {
            Task {
                await fetchPreviousLiveSessions()
            }
        }
        .onDisappear {
            if liveService.isRecording {
                liveService.stopSession()
            }
            persistCurrentSessionHistory()
        }
    }
    
    private var exportMenuButton: some View {
        Menu {
            Button(action: {
                Task {
                    let saved = await saveCurrentSessionAsync()
                    await MainActor.run {
                        if saved {
                            bannerMessage = "Live session saved to Activity history."
                            HapticManager.shared.success()
                        } else {
                            saveErrorMessage = "Unable to save live session. Check your connection and try again."
                            HapticManager.shared.error()
                        }
                    }
                }
            }) {
                Label("Save to History", systemImage: "square.and.arrow.down")
            }
            
            Button(action: copyAllTranscript) {
                Label("Copy All Text", systemImage: "doc.on.doc")
            }
            
            ShareLink(item: exportContent, subject: Text("SpeakIT Live Session")) {
                Label("Share Transcript", systemImage: "square.and.arrow.up")
            }
            
            Divider()
            
            Button(role: .destructive, action: {
                showClearConfirmation = true
            }) {
                Label("Clear All", systemImage: "trash")
            }
        } label: {
            Image(systemName: "ellipsis.circle")
                .font(.speakitTitleSection)
                .foregroundColor(Color.speakitTextSecondary)
                .frame(width: SpeakITSpacing.minTouchTarget, height: SpeakITSpacing.minTouchTarget)
                .contentShape(Rectangle())
        }
        .accessibilityLabel("Session actions")
    }
    
    private var canExport: Bool {
        if studioMode == .solo {
            return !liveService.committedSegments.isEmpty || !liveService.partialTranscript.isEmpty
        } else {
            return !conversationHistory.isEmpty
        }
    }
    
    private var exportContent: String {
        if studioMode == .solo {
            return liveService.fullTranscriptText
        } else {
            return conversationHistory.map { bubble in
                "[\(bubble.speakerName) - \(bubble.speakerLanguage)]\nOriginal: \(bubble.originalText)\nTranslated: \(bubble.translatedText)\n"
            }.joined(separator: "\n")
        }
    }
    
    // MARK: - 1. Top Mode Switcher Bar
    private var modeSwitcherBar: some View {
        Picker("Live Mode", selection: $studioMode) {
            ForEach(LiveStudioMode.allCases) { mode in
                Text(mode.rawValue).tag(mode)
            }
        }
        .pickerStyle(.segmented)
        .onChange(of: studioMode) { _, newMode in
            HapticManager.shared.selection()
            if liveService.isRecording {
                liveService.stopSession()
            }
            if newMode == .conversation && !currentUserPlan.allowsLiveTranslation {
                bannerMessage = "Face-to-Face Conversation requires Pro Plus."
            }
        }
    }
    
    // MARK: - 2. Solo Header Strip
    private var soloHeaderControlsStrip: some View {
        HStack(spacing: 10) {
            // Mode Menu: Transcribe vs Translate
            Menu {
                Button(action: {
                    HapticManager.shared.selection()
                    liveService.mode = "transcribe"
                }) {
                    if liveService.mode == "transcribe" {
                        Label("Transcribe (Speech-to-text)", systemImage: "checkmark")
                    } else {
                        Text("Transcribe (Speech-to-text)")
                    }
                }

                Button(action: {
                    if !currentUserPlan.allowsLiveTranslation {
                        HapticManager.shared.warning()
                        appState.showPaywallSheet = true
                        bannerMessage = "Live Translation requires Pro Plus or Enterprise."
                    } else {
                        HapticManager.shared.selection()
                        liveService.mode = "translate"
                    }
                }) {
                    let label = "Translate\(currentUserPlan.allowsLiveTranslation ? "" : " (Pro Plus)")"
                    if liveService.mode == "translate" {
                        Label(label, systemImage: "checkmark")
                    } else {
                        Text(label)
                    }
                }
            } label: {
                HStack(spacing: 6) {
                    Image(systemName: liveService.mode == "translate" ? "character.bubble" : "waveform")
                    Text(liveService.mode == "translate" ? "Translate" : "Transcribe")
                    Image(systemName: "chevron.up.chevron.down")
                        .font(.speakitCaptionSmall.weight(.bold))
                }
                .font(.speakitCaption.weight(.semibold))
                .foregroundColor(Color.speakitTextPrimary)
                .padding(.horizontal, 14)
                .frame(minHeight: SpeakITSpacing.minTouchTarget)
                .background(Color.speakitCardSurface)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(Color.speakitBorder, lineWidth: 1))
            }
            .disabled(liveService.isRecording)
            .accessibilityLabel("Live mode: \(liveService.mode == "translate" ? "Translate" : "Transcribe")")
            
            Spacer()
            
            // Language Picker Menu
            Menu {
                ForEach(availableLanguages, id: \.code) { item in
                    Button(action: {
                        HapticManager.shared.selection()
                        liveService.languageCode = item.code
                    }) {
                        if liveService.languageCode == item.code {
                            Label(item.name, systemImage: "checkmark")
                        } else {
                            Text(item.name)
                        }
                    }
                }
            } label: {
                HStack(spacing: 5) {
                    Image(systemName: "globe")
                    Text(availableLanguages.first(where: { $0.code == liveService.languageCode })?.name ?? "Language")
                        .lineLimit(1)
                    Image(systemName: "chevron.up.chevron.down")
                        .font(.speakitCaptionSmall.weight(.bold))
                }
                .font(.speakitCaption.weight(.semibold))
                .foregroundColor(Color.speakitAccentText)
                .padding(.horizontal, 14)
                .frame(minHeight: SpeakITSpacing.minTouchTarget)
                .background(Color.speakitBadgeBackground)
                .clipShape(Capsule())
            }
            .disabled(liveService.isRecording)
            .accessibilityLabel("Speech language: \(availableLanguages.first(where: { $0.code == liveService.languageCode })?.name ?? "Language")")
        }
    }
    
    // MARK: - 3. Dynamic Audio Waveform Visualizer
    private var liveWaveformVisualizer: some View {
        HStack(spacing: 5) {
            ForEach(0..<11, id: \.self) { i in
                let factor = reduceMotion ? 0.5 : Float(sin(Double(i) * 0.7 + Double(Date().timeIntervalSince1970 * 5)))
                let height = liveService.isRecording
                    ? max(6, CGFloat(liveService.audioLevel * 44 * (0.5 + abs(factor) * 0.6)))
                    : 4
                
                RoundedRectangle(cornerRadius: 3)
                    .fill(liveService.isRecording ? Color.speakitPrimary : Color.speakitBorder)
                    .frame(width: 4, height: height)
                    .animation(reduceMotion ? nil : .easeOut(duration: 0.12), value: liveService.audioLevel)
            }
        }
        .frame(height: 38)
        .accessibilityHidden(true)
    }
    
    // MARK: - 4. Live Caption Area (Solo)
    private var transcriptScrollArea: some View {
        ScrollViewReader { proxy in
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 14) {
                    if liveService.committedSegments.isEmpty && liveService.partialTranscript.isEmpty {
                        soloEmptyState
                    } else {
                        ForEach(liveService.committedSegments) { segment in
                            VStack(alignment: .leading, spacing: 4) {
                                HStack {
                                    Text(segment.timeString)
                                        .font(.speakitCaptionSmall.weight(.semibold).monospacedDigit())
                                        .foregroundColor(Color.speakitTextTertiary)
                                    
                                    if segment.isTranslation {
                                        Text("EN")
                                            .font(.speakitCaptionSmall.weight(.bold))
                                            .foregroundColor(.white)
                                            .padding(.horizontal, 6)
                                            .padding(.vertical, 2)
                                            .background(Color.speakitPrimary)
                                            .clipShape(Capsule())
                                    }
                                    
                                    Spacer()
                                    
                                    Button(action: {
                                        LocalSpeechSpeaker.shared.speak(text: segment.text)
                                    }) {
                                        Image(systemName: "speaker.wave.2")
                                            .font(.speakitSecondary)
                                            .foregroundColor(Color.speakitAccentText)
                                            .frame(width: SpeakITSpacing.minTouchTarget, height: SpeakITSpacing.minTouchTarget)
                                            .contentShape(Rectangle())
                                    }
                                    .accessibilityLabel("Speak segment")
                                }
                                
                                Text(segment.text)
                                    .font(.speakitBody.weight(.medium))
                                    .foregroundColor(Color.speakitTextPrimary)
                                    .lineSpacing(4)
                                    .textSelection(.enabled)
                            }
                            .padding(14)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(Color.speakitCardSurface)
                            .cornerRadius(14)
                            .overlay(
                                RoundedRectangle(cornerRadius: 14)
                                    .stroke(Color.speakitBorder, lineWidth: 1)
                            )
                            .id(segment.id)
                        }
                        
                        if !liveService.partialTranscript.isEmpty {
                            HStack(alignment: .top, spacing: 8) {
                                Image(systemName: "waveform")
                                    .font(.speakitCaption)
                                    .foregroundColor(Color.speakitAccentText)
                                    .padding(.top, 4)
                                    .accessibilityHidden(true)
                                
                                Text(liveService.partialTranscript)
                                    .font(.speakitBody)
                                    .foregroundColor(Color.speakitTextPrimary)
                                    .lineSpacing(4)
                                    .italic()
                            }
                            .padding(14)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(Color.speakitBadgeBackground.opacity(0.6))
                            .cornerRadius(14)
                            .overlay(
                                RoundedRectangle(cornerRadius: 14)
                                    .stroke(Color.speakitPrimary.opacity(0.3), lineWidth: 1)
                            )
                            .id("partial")
                        }
                    }
                }
                .padding(.horizontal, SpeakITSpacing.screenMargin)
                .padding(.vertical, 12)
            }
            .onChange(of: liveService.committedSegments.count) { oldCount, newCount in
                if newCount > oldCount, let last = liveService.committedSegments.last {
                    appState.recordCharacterUsage(last.text.count)
                    if reduceMotion {
                        proxy.scrollTo(last.id, anchor: .bottom)
                    } else {
                        withAnimation {
                            proxy.scrollTo(last.id, anchor: .bottom)
                        }
                    }
                }
            }
            .onChange(of: liveService.partialTranscript) { _, _ in
                if reduceMotion {
                    proxy.scrollTo("partial", anchor: .bottom)
                } else {
                    withAnimation {
                        proxy.scrollTo("partial", anchor: .bottom)
                    }
                }
            }
        }
    }
    
    private var soloEmptyState: some View {
        VStack(spacing: 14) {
            Spacer(minLength: 40)
            
            ZStack {
                Circle()
                    .fill(Color.speakitBadgeBackground)
                    .frame(width: 72, height: 72)
                
                Image(systemName: "waveform.badge.mic")
                    .font(.speakitTitleLarge)
                    .foregroundColor(Color.speakitAccentText)
            }
            .accessibilityHidden(true)
            
            VStack(spacing: 4) {
                Text(liveService.mode == "translate" ? "Live English Translation" : "Live Speech Transcription")
                    .font(.speakitHeadline)
                    .foregroundColor(Color.speakitTextPrimary)
                
                Text("Tap the record button below and speak naturally. Real-time captions stream as you talk.")
                    .font(.speakitSecondary)
                    .foregroundColor(Color.speakitTextSecondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 24)
            }
            
            // Plan Quota Badge
            HStack(spacing: 6) {
                Image(systemName: currentUserPlan.allowsLiveTranscription ? "checkmark.seal.fill" : "lock.fill")
                    .font(.speakitCaptionSmall)
                Text(currentUserPlan.allowsLiveTranscription
                     ? "\(currentUserPlan.displayName) Plan: \(currentUserPlan.liveMinutesMonthlyQuota) mins/mo live"
                     : "Free Plan: Upgrade to Pro for Live mode")
                    .font(.speakitCaptionSmall.weight(.medium))
            }
            .foregroundColor(currentUserPlan.allowsLiveTranscription ? Color.speakitAccentText : Color.speakitTextSecondary)
            .padding(.horizontal, 12)
            .padding(.vertical, 6)
            .background(Color.speakitCardSurface)
            .clipShape(Capsule())
            .overlay(Capsule().stroke(Color.speakitBorder, lineWidth: 1))
            
            Spacer(minLength: 40)
        }
        .frame(maxWidth: .infinity)
    }
    
    // MARK: - 5. Solo Bottom Dock
    private var soloBottomDock: some View {
        VStack(spacing: 12) {
            if liveService.isRecording {
                HStack(spacing: 6) {
                    Image(systemName: "record.circle.fill")
                        .font(.speakitCaptionSmall)
                        .foregroundColor(Color.speakitDestructive)
                        .accessibilityHidden(true)
                    Text(formatSeconds(liveService.elapsedSeconds))
                        .font(.speakitMonoBadge)
                        .foregroundColor(Color.speakitTextPrimary)
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(Color.speakitCardSurface)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(Color.speakitBorder, lineWidth: 1))
                .transition(reduceMotion ? .opacity : .scale.combined(with: .opacity))
            }
            
            Button(action: {
                if liveService.isRecording {
                    let text = liveService.fullTranscriptText.trimmingCharacters(in: .whitespacesAndNewlines)
                    if !text.isEmpty {
                        appState.recordCharacterUsage(text.count)
                    }
                    liveService.stopSession()
                    persistCurrentSessionHistory()
                } else {
                    if !currentUserPlan.allowsLiveTranscription {
                        HapticManager.shared.warning()
                        appState.showPaywallSheet = true
                        bannerMessage = "Live Transcription requires a Pro plan or higher."
                        return
                    }
                    if let user = appState.currentUser, appState.effectiveRemainingCharacters(for: user) <= 0 {
                        HapticManager.shared.warning()
                        appState.showPaywallSheet = true
                        bannerMessage = "Character quota exhausted. Please upgrade your plan."
                        return
                    }
                    Task {
                        await liveService.startSession()
                    }
                }
            }) {
                ZStack {
                    if liveService.isRecording {
                        Circle()
                            .stroke(Color.speakitDestructive.opacity(0.3), lineWidth: 4)
                            .frame(width: 84, height: 84)
                        
                        Circle()
                            .fill(Color.speakitDestructive)
                            .frame(width: 68, height: 68)
                        
                        RoundedRectangle(cornerRadius: 4)
                            .fill(.white)
                            .frame(width: 22, height: 22)
                    } else {
                        Circle()
                            .fill(Color.speakitPrimary)
                            .frame(width: 68, height: 68)
                        
                        Image(systemName: "mic.fill")
                            .font(.speakitTitleSection)
                            .foregroundColor(.white)
                    }
                }
            }
            .buttonStyle(.plain)
            .accessibilityLabel(liveService.isRecording ? "Stop Live Session" : "Start Live Session")
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 16)
    }
    
    // MARK: - 6. Face-to-Face Two-Person Conversation View
    private var conversationView: some View {
        VStack(spacing: 0) {
            if !isConversationSessionStarted {
                faceToFaceSessionLauncher
            } else {
                activeConversationDialogueView
            }
        }
    }
    
    // MARK: - Active Session Top Toolbar
    private var activeConversationTopBar: some View {
        HStack(spacing: 8) {
            // Live indicator & title
            HStack(spacing: 6) {
                Image(systemName: liveService.isRecording ? "record.circle.fill" : "checkmark.circle.fill")
                    .font(.speakitCaptionSmall)
                    .foregroundColor(liveService.isRecording ? Color.speakitDestructive : Color.speakitSuccess)
                    .accessibilityHidden(true)
                
                Text(resolvedSessionTitle)
                    .font(.speakitSecondary.weight(.bold))
                    .foregroundColor(Color.speakitTextPrimary)
                    .lineLimit(1)
            }
            
            Spacer()
            
            // "New Session" button
            Button(action: {
                showNewSessionConfirmation = true
            }) {
                HStack(spacing: 4) {
                    Image(systemName: "plus")
                    Text("New")
                }
                .font(.speakitCaption.weight(.bold))
                .foregroundColor(Color.speakitAccentText)
                .padding(.horizontal, 12)
                .frame(minHeight: SpeakITSpacing.minTouchTarget)
                .background(Color.speakitBadgeBackground)
                .clipShape(Capsule())
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Start new session")
            
            // "End & Save" button
            Button(action: {
                let idToSave = currentSessionId
                let uuidToSave = currentSessionUuid
                let historyToSave = conversationHistory
                let titleToSave = resolvedSessionTitle
                persistCurrentSessionHistory(sessionId: idToSave, sessionUuid: uuidToSave, bubbles: historyToSave, explicitTitle: titleToSave)
                withAnimation {
                    isConversationSessionStarted = false
                    conversationHistory.removeAll()
                    sessionTitle = ""
                    currentSessionId = nil
                    currentSessionUuid = UUID().uuidString
                    lastPersistedTranscript = nil
                }
            }) {
                HStack(spacing: 4) {
                    Image(systemName: "checkmark")
                    Text("End")
                }
                .font(.speakitCaption.weight(.bold))
                .foregroundColor(Color.speakitTextSecondary)
                .padding(.horizontal, 12)
                .frame(minHeight: SpeakITSpacing.minTouchTarget)
                .background(Color.speakitCardSurface)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(Color.speakitBorder, lineWidth: 1))
            }
            .buttonStyle(.plain)
            .accessibilityLabel("End and save session")
        }
        .padding(.horizontal, SpeakITSpacing.screenMargin)
        .padding(.vertical, 6)
        .background(Color.speakitCardSurface)
        .overlay(
            Rectangle().frame(height: 1).foregroundColor(Color.speakitBorder),
            alignment: .bottom
        )
    }
    
    // MARK: - Face-to-Face Session Setup Launcher
    private var faceToFaceSessionLauncher: some View {
        ScrollView {
            LazyVStack(spacing: 24) {

                // Title
                VStack(spacing: 4) {
                    Text("New Session")
                        .font(.speakitTitleSection)
                        .foregroundColor(Color.speakitTextPrimary)
                    Text("Set up speakers and languages before starting.")
                        .font(.speakitSecondary)
                        .foregroundColor(Color.speakitTextSecondary)
                }
                .padding(.top, 8)

                // Grouped Setup Card
                VStack(spacing: 0) {

                    // Session Name row
                    rowContainer {
                        HStack(spacing: 8) {
                            Text("Session Name")
                                .font(.speakitSecondary.weight(.medium))
                                .foregroundColor(Color.speakitTextPrimary)
                            Spacer()
                            TextField("Optional name…", text: $sessionTitle)
                                .font(.speakitSecondary)
                                .foregroundColor(Color.speakitTextSecondary)
                                .multilineTextAlignment(.trailing)
                            
                            Button(action: {
                                HapticManager.shared.light()
                                sessionTitle = generateDefaultSessionName()
                            }) {
                                Image(systemName: "dice")
                                    .font(.speakitSecondary.weight(.medium))
                                    .foregroundColor(Color.speakitTextTertiary)
                                    .frame(width: SpeakITSpacing.minTouchTarget, height: SpeakITSpacing.minTouchTarget)
                                    .contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Generate random session name")
                        }
                    }

                    rowDivider

                    // Speaker 1 setup
                    speakerSetupRow(
                        label: "Speaker 1",
                        name: $speaker1Name,
                        side: .personA,
                        accentColor: Color.speakitAccentText,
                        languageCode: $personALang,
                        gender: $speaker1Gender,
                        voiceId: $speaker1VoiceId
                    )

                    // Swap languages row
                    HStack {
                        Spacer()
                        Button(action: {
                            HapticManager.shared.selection()
                            let performSwap = {
                                swapRotation += 180
                                let tmp = personALang
                                personALang = personBLang
                                personBLang = tmp
                                ensureValidVoice(for: speaker1Gender, language: personALang, voiceId: &speaker1VoiceId)
                                ensureValidVoice(for: speaker2Gender, language: personBLang, voiceId: &speaker2VoiceId)
                            }
                            if reduceMotion {
                                performSwap()
                            } else {
                                withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) {
                                    performSwap()
                                }
                            }
                        }) {
                            Label("Swap languages", systemImage: "arrow.up.arrow.down")
                                .font(.speakitCaption.weight(.semibold))
                                .foregroundColor(Color.speakitAccentText)
                                .rotationEffect(reduceMotion ? .zero : .degrees(0))
                                .frame(minHeight: SpeakITSpacing.minTouchTarget)
                                .padding(.horizontal, 12)
                                .contentShape(Rectangle())
                        }
                        Spacer()
                    }
                    .background(Color.speakitCardSurface)
                    .overlay(Rectangle().frame(height: 0.4).foregroundColor(Color.speakitBorder), alignment: .top)
                    .overlay(Rectangle().frame(height: 0.4).foregroundColor(Color.speakitBorder), alignment: .bottom)

                    // Speaker 2 setup
                    speakerSetupRow(
                        label: "Speaker 2",
                        name: $speaker2Name,
                        side: .personB,
                        accentColor: Color.speakitSecondary,
                        languageCode: $personBLang,
                        gender: $speaker2Gender,
                        voiceId: $speaker2VoiceId
                    )
                }
                .background(Color.speakitCardSurface)
                .clipShape(RoundedRectangle(cornerRadius: 14))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.speakitBorder, lineWidth: 0.5))

                // Start CTA
                SpeakITButton(
                    title: "Start Session",
                    icon: "mic.fill",
                    style: .primary
                ) {
                    if let user = appState.currentUser, appState.effectiveRemainingCharacters(for: user) <= 0 {
                        HapticManager.shared.warning()
                        appState.showPaywallSheet = true
                        bannerMessage = "Character quota exhausted. Please upgrade your plan."
                        return
                    }
                    HapticManager.shared.success()
                    withAnimation {
                        currentSessionId = nil
                        currentSessionUuid = UUID().uuidString
                        lastPersistedTranscript = nil
                        conversationHistory.removeAll()
                        if sessionTitle.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                            sessionTitle = generateDefaultSessionName()
                        }
                        isConversationSessionStarted = true
                    }
                }

                // Previous Sessions Section
                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Text("Previous Sessions")
                            .font(.speakitCaption.weight(.semibold))
                            .foregroundColor(Color.speakitTextSecondary)
                        
                        Spacer()
                        
                        if isLoadingPreviousSessions {
                            ProgressView()
                                .scaleEffect(0.8)
                        } else {
                            Button(action: {
                                Task {
                                    await fetchPreviousLiveSessions()
                                }
                            }) {
                                Image(systemName: "arrow.clockwise")
                                    .font(.speakitCaption.weight(.semibold))
                                    .foregroundColor(Color.speakitTextSecondary)
                                    .frame(width: SpeakITSpacing.minTouchTarget, height: SpeakITSpacing.minTouchTarget)
                                    .contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Refresh previous sessions")
                        }
                    }
                    .padding(.top, 4)
                    
                    if let prevErr = previousSessionsError {
                        HStack(spacing: 10) {
                            Image(systemName: "exclamationmark.triangle.fill")
                                .foregroundColor(Color.speakitWarning)
                            Text(prevErr)
                                .font(.speakitCaption)
                                .foregroundColor(Color.speakitTextSecondary)
                            Spacer()
                            Button("Retry") {
                                Task { await fetchPreviousLiveSessions() }
                            }
                            .font(.speakitCaption.weight(.bold))
                            .foregroundColor(Color.speakitAccentText)
                            .frame(minHeight: SpeakITSpacing.minTouchTarget)
                        }
                        .padding(12)
                        .background(Color.speakitCardSurface)
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.speakitBorder, lineWidth: 0.5))
                    } else if previousLiveSessions.isEmpty && !isLoadingPreviousSessions {
                        HStack {
                            Spacer()
                            VStack(spacing: 6) {
                                Image(systemName: "bubble.left.and.bubble.right")
                                    .font(.speakitTitleSection)
                                    .foregroundColor(Color.speakitTextTertiary)
                                    .accessibilityHidden(true)
                                Text("No previous sessions")
                                    .font(.speakitSecondary.weight(.medium))
                                    .foregroundColor(Color.speakitTextSecondary)
                                Text("Completed conversations appear here so you can continue them anytime.")
                                    .font(.speakitCaption)
                                    .foregroundColor(Color.speakitTextTertiary)
                                    .multilineTextAlignment(.center)
                            }
                            .padding(.vertical, 20)
                            .padding(.horizontal, 12)
                            Spacer()
                        }
                        .background(Color.speakitCardSurface)
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.speakitBorder, lineWidth: 0.5))
                    } else {
                        LazyVStack(spacing: 8) {
                            ForEach(previousLiveSessions) { item in
                                Button(action: {
                                    HapticManager.shared.selection()
                                    continuePreviousSession(item)
                                }) {
                                    HStack(spacing: 12) {
                                        ZStack {
                                            Circle()
                                                .fill(Color.speakitBadgeBackground)
                                                .frame(width: 38, height: 38)
                                            Image(systemName: "bubble.left.and.bubble.right.fill")
                                                .font(.speakitSecondary.weight(.bold))
                                                .foregroundColor(Color.speakitAccentText)
                                        }
                                        .accessibilityHidden(true)
                                        
                                        VStack(alignment: .leading, spacing: 3) {
                                            Text(item.liveChatTitle)
                                                .font(.speakitSecondary.weight(.semibold))
                                                .foregroundColor(Color.speakitTextPrimary)
                                                .lineLimit(1)
                                            
                                            HStack(spacing: 6) {
                                                Text("\(item.liveChatTurnCount) \(item.liveChatTurnCount == 1 ? "turn" : "turns")")
                                                    .font(.speakitCaption.weight(.medium))
                                                    .foregroundColor(Color.speakitTextSecondary)
                                                Text("•")
                                                    .font(.speakitCaptionSmall)
                                                    .foregroundColor(Color.speakitTextTertiary)
                                                Text(item.formattedDateAndTime)
                                                    .font(.speakitCaption)
                                                    .foregroundColor(Color.speakitTextTertiary)
                                            }
                                        }
                                        
                                        Spacer()
                                        
                                        HStack(spacing: 4) {
                                            Text("Continue")
                                            Image(systemName: "arrow.right")
                                        }
                                        .font(.speakitCaption.weight(.semibold))
                                        .foregroundColor(Color.speakitAccentText)
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 6)
                                        .background(Color.speakitBadgeBackground)
                                        .clipShape(Capsule())
                                    }
                                    .padding(12)
                                    .frame(minHeight: SpeakITSpacing.minTouchTarget)
                                    .background(Color.speakitCardSurface)
                                    .clipShape(RoundedRectangle(cornerRadius: 14))
                                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.speakitBorder, lineWidth: 0.5))
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
            }
            .padding(.horizontal, SpeakITSpacing.screenMargin)
            .padding(.bottom, 24)
        }
        .refreshable {
            await fetchPreviousLiveSessions()
        }
    }

    // MARK: - Launcher Helpers

    @ViewBuilder
    private func speakerSetupRow(
        label: String,
        name: Binding<String>,
        side: SpeakerSide,
        accentColor: Color,
        languageCode: Binding<String>,
        gender: Binding<SpeakerGender>,
        voiceId: Binding<String?>
    ) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 8) {
                Image(systemName: "person.wave.2.fill")
                    .font(.speakitCaption)
                    .foregroundColor(accentColor)
                    .accessibilityHidden(true)

                TextField(label, text: name)
                    .font(.speakitHeadline)
                    .foregroundColor(Color.speakitTextPrimary)

                Button(action: {
                    tempSpeakerName = name.wrappedValue
                    editingSpeaker = side
                    showRenameAlert = true
                }) {
                    Image(systemName: "pencil")
                        .font(.speakitCaption.weight(.medium))
                        .foregroundColor(Color.speakitTextTertiary)
                        .frame(width: SpeakITSpacing.minTouchTarget, height: SpeakITSpacing.minTouchTarget)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Rename \(label)")
            }

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    languagePicker(code: languageCode, accentColor: accentColor) {
                        ensureValidVoice(for: gender.wrappedValue, language: languageCode.wrappedValue, voiceId: &voiceId.wrappedValue)
                    }
                    genderDropdownMenu(gender: gender, accentColor: accentColor) {
                        ensureValidVoice(for: gender.wrappedValue, language: languageCode.wrappedValue, voiceId: &voiceId.wrappedValue)
                    }
                    voiceDropdownMenu(
                        selectedVoiceId: voiceId,
                        gender: gender.wrappedValue,
                        language: languageCode.wrappedValue,
                        accentColor: accentColor
                    )
                }
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 10)
        .background(Color.speakitCardSurface)
    }

    @ViewBuilder
    private func rowContainer<Content: View>(@ViewBuilder _ content: () -> Content) -> some View {
        content()
            .padding(.horizontal, 14)
            .frame(minHeight: 48)
            .background(Color.speakitCardSurface)
    }

    private var rowDivider: some View {
        Divider()
            .padding(.leading, 14)
            .background(Color.speakitBorder)
    }

    @ViewBuilder
    private func languagePicker(code: Binding<String>, accentColor: Color, onChanged: (() -> Void)? = nil) -> some View {
        let langName = availableLanguages.first(where: { $0.code == code.wrappedValue })?.name ?? code.wrappedValue
        Menu {
            ForEach(availableLanguages, id: \.code) { item in
                Button(action: {
                    HapticManager.shared.selection()
                    code.wrappedValue = item.code
                    onChanged?()
                }) {
                    if code.wrappedValue == item.code {
                        Label(item.name, systemImage: "checkmark")
                    } else {
                        Text(item.name)
                    }
                }
            }
        } label: {
            HStack(spacing: 4) {
                Image(systemName: "globe")
                Text(langName)
                    .lineLimit(1)
                Image(systemName: "chevron.up.chevron.down")
                    .font(.speakitCaptionSmall)
            }
            .font(.speakitCaption.weight(.medium))
            .foregroundColor(accentColor)
            .padding(.horizontal, 12)
            .frame(minHeight: SpeakITSpacing.minTouchTarget)
            .background(accentColor.opacity(0.12))
            .clipShape(Capsule())
        }
        .accessibilityLabel("Language: \(langName)")
    }
    
    // MARK: - Voice & Gender Filtration Helpers
    
    private func ensureValidVoice(for gender: SpeakerGender, language: String, voiceId: inout String?) {
        guard let id = voiceId, id != "auto" else { return }
        let validVoices = LocalSpeechSpeaker.allAvailableVoices(for: gender)
        if !validVoices.contains(where: { $0.identifier == id }) {
            voiceId = nil
        }
    }

    @ViewBuilder
    private func genderDropdownMenu(
        gender: Binding<SpeakerGender>,
        accentColor: Color,
        onChanged: (() -> Void)? = nil
    ) -> some View {
        Menu {
            ForEach(SpeakerGender.allCases) { option in
                Button(action: {
                    HapticManager.shared.selection()
                    gender.wrappedValue = option
                    onChanged?()
                }) {
                    if gender.wrappedValue == option {
                        Label(option.rawValue, systemImage: "checkmark")
                    } else {
                        Text(option.rawValue)
                    }
                }
            }
        } label: {
            HStack(spacing: 4) {
                Text(gender.wrappedValue.rawValue)
                    .lineLimit(1)
                Image(systemName: "chevron.up.chevron.down")
                    .font(.speakitCaptionSmall)
            }
            .font(.speakitCaption.weight(.medium))
            .foregroundColor(accentColor)
            .padding(.horizontal, 12)
            .frame(minHeight: SpeakITSpacing.minTouchTarget)
            .background(accentColor.opacity(0.12))
            .clipShape(Capsule())
        }
        .accessibilityLabel("Voice gender: \(gender.wrappedValue.rawValue)")
    }

    @ViewBuilder
    private func voiceDropdownMenu(
        selectedVoiceId: Binding<String?>,
        gender: SpeakerGender,
        language: String,
        accentColor: Color
    ) -> some View {
        let matchingVoices = LocalSpeechSpeaker.matchingVoices(for: language, gender: gender)
        let allGenderVoices = LocalSpeechSpeaker.allAvailableVoices(for: gender)
        let otherVoices = allGenderVoices.filter { v in !matchingVoices.contains(where: { $0.identifier == v.identifier }) }
        let currentId = selectedVoiceId.wrappedValue ?? "auto"
        let langName = availableLanguages.first(where: { $0.code == language })?.name ?? language
        
        let displayName: String = {
            if let id = selectedVoiceId.wrappedValue, id != "auto",
               let matched = (matchingVoices + otherVoices).first(where: { $0.identifier == id }) {
                return matched.name.components(separatedBy: " (").first ?? matched.name
            }
            return "Auto Voice"
        }()

        Menu {
            Button(action: {
                HapticManager.shared.selection()
                selectedVoiceId.wrappedValue = nil
            }) {
                if currentId == "auto" {
                    Label("Auto (\(gender.rawValue))", systemImage: "checkmark")
                } else {
                    Text("Auto (\(gender.rawValue))")
                }
            }

            if !matchingVoices.isEmpty {
                Section("Matching Voices (\(langName))") {
                    ForEach(matchingVoices, id: \.identifier) { voice in
                        Button(action: {
                            HapticManager.shared.selection()
                            selectedVoiceId.wrappedValue = voice.identifier
                        }) {
                            let label = "\(voice.name) — \(LocalSpeechSpeaker.voiceSubtitle(for: voice))"
                            if currentId == voice.identifier {
                                Label(label, systemImage: "checkmark")
                            } else {
                                Text(label)
                            }
                        }
                    }
                }
            }

            if !otherVoices.isEmpty {
                Section(matchingVoices.isEmpty ? "Available Voices (\(gender.rawValue))" : "Other Available Voices") {
                    ForEach(otherVoices, id: \.identifier) { voice in
                        Button(action: {
                            HapticManager.shared.selection()
                            selectedVoiceId.wrappedValue = voice.identifier
                        }) {
                            let label = "\(voice.name) — \(LocalSpeechSpeaker.voiceSubtitle(for: voice))"
                            if currentId == voice.identifier {
                                Label(label, systemImage: "checkmark")
                            } else {
                                Text(label)
                            }
                        }
                    }
                }
            }

            Divider()

            Button(action: {
                HapticManager.shared.light()
                LocalSpeechSpeaker.shared.testVoice(
                    languageCode: language,
                    gender: gender,
                    voiceIdentifier: selectedVoiceId.wrappedValue
                )
            }) {
                Label("Preview Voice", systemImage: "play.circle.fill")
            }
        } label: {
            HStack(spacing: 4) {
                Image(systemName: "waveform")
                Text(displayName)
                    .lineLimit(1)
                Image(systemName: "chevron.up.chevron.down")
                    .font(.speakitCaptionSmall)
            }
            .font(.speakitCaption.weight(.medium))
            .foregroundColor(Color.speakitTextPrimary)
            .padding(.horizontal, 12)
            .frame(minHeight: SpeakITSpacing.minTouchTarget)
            .background(Color.speakitBadgeBackground)
            .clipShape(Capsule())
            .overlay(Capsule().stroke(Color.speakitBorder, lineWidth: 0.5))
        }
        .accessibilityLabel("Speaker voice: \(displayName)")
    }

    // MARK: - Active Conversation Dialogue View
    private var activeConversationDialogueView: some View {
        VStack(spacing: 0) {
            activeConversationTopBar
            
            // Conversation Dialogue Scroll
            ScrollViewReader { proxy in
                ScrollView {
                    LazyVStack(spacing: 14) {
                        ForEach(conversationHistory) { bubble in
                            conversationTurnCard(bubble)
                        }
                        
                        if liveService.isRecording, let active = activeSpeaker {
                            let liveSpeech = liveService.fullTranscriptText
                            let isSpeakerA = active == .personA
                            HStack {
                                if !isSpeakerA { Spacer(minLength: 24) }
                                VStack(alignment: isSpeakerA ? .leading : .trailing, spacing: 6) {
                                    HStack(spacing: 6) {
                                        Image(systemName: "record.circle.fill")
                                            .font(.speakitCaptionSmall)
                                            .foregroundColor(Color.speakitDestructive)
                                            .accessibilityHidden(true)
                                        Text("\(isSpeakerA ? speaker1Name : speaker2Name) is speaking…")
                                            .font(.speakitCaptionSmall.weight(.bold))
                                            .foregroundColor(isSpeakerA ? Color.speakitAccentText : Color.speakitSecondary)
                                    }
                                    Text(liveSpeech.isEmpty ? "Listening for speech…" : liveSpeech)
                                        .font(.speakitBody)
                                        .foregroundColor(liveSpeech.isEmpty ? Color.speakitTextTertiary : Color.speakitTextPrimary)
                                        .italic()
                                }
                                .padding(14)
                                .background(
                                    isSpeakerA
                                        ? Color.speakitBadgeBackground.opacity(0.7)
                                        : Color.speakitSecondary.opacity(0.12)
                                )
                                .cornerRadius(SpeakITSpacing.cardRadius)
                                .overlay(
                                    RoundedRectangle(cornerRadius: SpeakITSpacing.cardRadius)
                                        .stroke(isSpeakerA ? Color.speakitPrimary.opacity(0.3) : Color.speakitSecondary.opacity(0.3), lineWidth: 1)
                                )
                                if isSpeakerA { Spacer(minLength: 24) }
                            }
                            .id("conv-active-turn")
                        }
                    }
                    .padding(.horizontal, SpeakITSpacing.screenMargin)
                    .padding(.vertical, 12)
                }
                .onChange(of: conversationHistory.count) { _, _ in
                    if let last = conversationHistory.last {
                        if reduceMotion {
                            proxy.scrollTo(last.id, anchor: .bottom)
                        } else {
                            withAnimation { proxy.scrollTo(last.id, anchor: .bottom) }
                        }
                    }
                }
                .onChange(of: liveService.fullTranscriptText) { _, _ in
                    if reduceMotion {
                        proxy.scrollTo("conv-active-turn", anchor: .bottom)
                    } else {
                        withAnimation { proxy.scrollTo("conv-active-turn", anchor: .bottom) }
                    }
                }
            }
            
            // Dual Push-to-Talk Mic Dock
            dualConversationDock
        }
    }
    
    private func conversationTurnCard(_ bubble: ConversationBubble) -> some View {
        let isSpeakerA = bubble.speakerSide == .personA
        let bubbleColor: Color = isSpeakerA ? Color.speakitAccentText : Color.speakitSecondary
        let bubbleBg: Color = isSpeakerA
            ? Color.speakitBadgeBackground
            : Color.speakitCard
        let targetLangName = availableLanguages.first(where: { $0.code == bubble.targetLanguage })?.name ?? bubble.targetLanguage

        let tl: CGFloat = isSpeakerA ? 4  : 18
        let tr: CGFloat = isSpeakerA ? 18 : 4
        let bl: CGFloat = 18
        let br: CGFloat = 18

        return HStack(alignment: .bottom, spacing: 8) {
            if isSpeakerA {
                avatarCircle(initial: String(bubble.speakerName.prefix(1)), color: bubbleColor)
            } else {
                Spacer(minLength: 44)
            }

            VStack(alignment: isSpeakerA ? .leading : .trailing, spacing: 4) {
                // Speaker name + timestamp row
                HStack(spacing: 6) {
                    if !isSpeakerA { Spacer() }
                    Text(bubble.speakerName)
                        .font(.speakitCaptionSmall.weight(.bold))
                        .foregroundColor(bubbleColor)
                    Text("·")
                        .foregroundColor(Color.speakitTextTertiary)
                        .font(.speakitCaptionSmall)
                    Text(bubble.timestamp, style: .time)
                        .font(.speakitCaptionSmall)
                        .foregroundColor(Color.speakitTextTertiary)
                    if isSpeakerA { Spacer() }
                }

                // Bubble body
                VStack(alignment: isSpeakerA ? .leading : .trailing, spacing: 6) {
                    Text(bubble.originalText)
                        .font(.speakitSecondary)
                        .foregroundColor(Color.speakitTextPrimary.opacity(0.85))
                        .fixedSize(horizontal: false, vertical: true)
                        .textSelection(.enabled)

                    if bubble.isTranslating {
                        HStack(spacing: 5) {
                            ProgressView()
                                .scaleEffect(0.7)
                                .tint(bubbleColor)
                            Text("Translating to \(targetLangName)…")
                                .font(.speakitCaption)
                                .foregroundColor(Color.speakitTextTertiary)
                                .italic()
                        }
                    } else if let err = bubble.translationError {
                        Rectangle()
                            .fill(Color.speakitDestructive.opacity(0.25))
                            .frame(height: 1)
                        HStack(spacing: 8) {
                            Text(err)
                                .font(.speakitCaption)
                                .foregroundColor(Color.speakitDestructive)
                            Button("Retry") {
                                retryBubbleTranslation(bubble)
                            }
                            .font(.speakitCaption.weight(.bold))
                            .foregroundColor(Color.speakitAccentText)
                            .frame(minHeight: SpeakITSpacing.minTouchTarget)
                        }
                    } else if !bubble.translatedText.isEmpty && bubble.translatedText != bubble.originalText {
                        Rectangle()
                            .fill(bubbleColor.opacity(0.25))
                            .frame(height: 1)

                        HStack(alignment: .top, spacing: 6) {
                            if !isSpeakerA { Spacer() }
                            VStack(alignment: isSpeakerA ? .leading : .trailing, spacing: 2) {
                                HStack(spacing: 3) {
                                    Image(systemName: "arrow.right.circle.fill")
                                        .font(.speakitCaptionSmall.weight(.bold))
                                    Text(targetLangName)
                                        .font(.speakitCaptionSmall.weight(.bold))
                                }
                                .foregroundColor(bubbleColor)

                                Text(bubble.translatedText)
                                    .font(.speakitBody.weight(.semibold))
                                    .foregroundColor(Color.speakitTextPrimary)
                                    .fixedSize(horizontal: false, vertical: true)
                                    .textSelection(.enabled)
                                    .multilineTextAlignment(isSpeakerA ? .leading : .trailing)
                            }
                            if isSpeakerA { Spacer() }

                            // Play translated text button
                            Button(action: {
                                HapticManager.shared.light()
                                LocalSpeechSpeaker.shared.speak(
                                    text: bubble.translatedText,
                                    languageCode: bubble.targetLanguage,
                                    gender: bubble.speakerGender,
                                    voiceIdentifier: bubble.speakerVoiceIdentifier
                                )
                            }) {
                                Image(systemName: "speaker.wave.2.fill")
                                    .font(.speakitCaption.weight(.semibold))
                                    .foregroundColor(bubbleColor)
                                    .frame(width: SpeakITSpacing.minTouchTarget, height: SpeakITSpacing.minTouchTarget)
                                    .background(bubbleColor.opacity(0.15))
                                    .clipShape(Circle())
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Play translation")
                        }
                    }
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 10)
                .background(bubbleBg)
                .clipShape(
                    RoundedCornerShape(tl: tl, tr: tr, bl: bl, br: br)
                )
                .overlay(
                    RoundedCornerShape(tl: tl, tr: tr, bl: bl, br: br)
                        .stroke(bubbleColor.opacity(0.2), lineWidth: 1)
                )
            }

            if !isSpeakerA {
                avatarCircle(initial: String(bubble.speakerName.prefix(1)), color: bubbleColor)
            } else {
                Spacer(minLength: 44)
            }
        }
        .id(bubble.id)
        .transition(reduceMotion ? .opacity : .asymmetric(
            insertion: .move(edge: isSpeakerA ? .leading : .trailing).combined(with: .opacity),
            removal: .opacity
        ))
    }

    private func avatarCircle(initial: String, color: Color) -> some View {
        ZStack {
            Circle()
                .fill(color.opacity(0.18))
                .frame(width: 32, height: 32)
            Text(initial.uppercased())
                .font(.speakitSecondary.weight(.bold))
                .foregroundColor(color)
        }
        .accessibilityHidden(true)
    }

    // MARK: - Face-to-Face Minimal Animated Mic Button

    private struct FaceToFaceMicButton: View {
        let side: SpeakerSide
        let speakerLabel: String
        let accentColor: Color
        let isActive: Bool
        let action: () -> Void

        @State private var isPulsing: Bool = false
        @Environment(\.accessibilityReduceMotion) private var reduceMotion

        var body: some View {
            Button(action: {
                action()
            }) {
                ZStack {
                    if isActive && !reduceMotion {
                        Circle()
                            .stroke(Color.speakitDestructive.opacity(isPulsing ? 0.2 : 0.55), lineWidth: 2.5)
                            .frame(width: 76, height: 76)
                            .scaleEffect(isPulsing ? 1.16 : 0.98)

                        Circle()
                            .fill(Color.speakitDestructive.opacity(isPulsing ? 0.1 : 0.2))
                            .frame(width: 70, height: 70)
                            .scaleEffect(isPulsing ? 1.08 : 0.96)
                    }

                    Circle()
                        .fill(isActive ? Color.speakitDestructive : accentColor)
                        .frame(width: 62, height: 62)

                    if isActive {
                        if reduceMotion {
                            RoundedRectangle(cornerRadius: 4)
                                .fill(.white)
                                .frame(width: 20, height: 20)
                        } else {
                            HStack(spacing: 3.5) {
                                RoundedRectangle(cornerRadius: 2)
                                    .fill(.white)
                                    .frame(width: 3.5, height: isPulsing ? 20 : 8)
                                RoundedRectangle(cornerRadius: 2)
                                    .fill(.white)
                                    .frame(width: 3.5, height: isPulsing ? 10 : 24)
                                RoundedRectangle(cornerRadius: 2)
                                    .fill(.white)
                                    .frame(width: 3.5, height: isPulsing ? 22 : 12)
                            }
                            .frame(height: 26)
                        }
                    } else {
                        Image(systemName: "mic.fill")
                            .font(.speakitTitleSection)
                            .foregroundColor(.white)
                    }
                }
                .frame(width: 82, height: 82)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(isActive ? "Stop recording \(speakerLabel)" : "Record \(speakerLabel)")
            .onChange(of: isActive) { _, active in
                if active && !reduceMotion {
                    withAnimation(.easeInOut(duration: 0.8).repeatForever(autoreverses: true)) {
                        isPulsing = true
                    }
                } else {
                    isPulsing = false
                }
            }
            .onAppear {
                if isActive && !reduceMotion {
                    withAnimation(.easeInOut(duration: 0.8).repeatForever(autoreverses: true)) {
                        isPulsing = true
                    }
                }
            }
        }
    }

    private var dualConversationDock: some View {
        VStack(spacing: 12) {
            // Row 1: Dual Mics
            HStack(spacing: 8) {
                FaceToFaceMicButton(
                    side: .personA,
                    speakerLabel: speaker1Name,
                    accentColor: Color.speakitPrimary,
                    isActive: liveService.isRecording && activeSpeaker == .personA
                ) {
                    handleSpeakerTurn(.personA, lang: personALang)
                }
                .frame(maxWidth: .infinity)

                Color.clear
                    .frame(width: 44, height: 1)

                FaceToFaceMicButton(
                    side: .personB,
                    speakerLabel: speaker2Name,
                    accentColor: Color.speakitSecondary,
                    isActive: liveService.isRecording && activeSpeaker == .personB
                ) {
                    handleSpeakerTurn(.personB, lang: personBLang)
                }
                .frame(maxWidth: .infinity)
            }

            // Row 2: Speaker Names & Languages with Swap Button
            HStack(alignment: .center, spacing: 8) {
                VStack(spacing: 4) {
                    Button(action: {
                        tempSpeakerName = speaker1Name
                        editingSpeaker = .personA
                        showRenameAlert = true
                    }) {
                        Text(speaker1Name)
                            .font(.speakitCaption.weight(.bold))
                            .foregroundColor(Color.speakitAccentText)
                            .lineLimit(1)
                            .frame(minHeight: SpeakITSpacing.minTouchTarget)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Rename \(speaker1Name)")

                    Menu {
                        ForEach(availableLanguages, id: \.code) { item in
                            Button(action: {
                                HapticManager.shared.selection()
                                personALang = item.code
                                ensureValidVoice(for: speaker1Gender, language: personALang, voiceId: &speaker1VoiceId)
                            }) {
                                if personALang == item.code {
                                    Label(item.name, systemImage: "checkmark")
                                } else {
                                    Text(item.name)
                                }
                            }
                        }
                    } label: {
                        HStack(spacing: 4) {
                            Text(availableLanguages.first(where: { $0.code == personALang })?.name ?? "Hindi")
                                .font(.speakitCaptionSmall.weight(.semibold))
                                .foregroundColor(Color.speakitTextPrimary)
                                .lineLimit(1)
                            Image(systemName: "chevron.down")
                                .font(.speakitCaptionSmall.weight(.bold))
                                .foregroundColor(Color.speakitTextSecondary)
                        }
                        .padding(.horizontal, 12)
                        .frame(minHeight: SpeakITSpacing.minTouchTarget)
                        .background(Color.speakitBadgeBackground)
                        .clipShape(Capsule())
                        .overlay(
                            Capsule().stroke(Color.speakitBorder.opacity(0.6), lineWidth: 0.5)
                        )
                    }
                    .disabled(liveService.isRecording)
                    .accessibilityLabel("\(speaker1Name) language: \(availableLanguages.first(where: { $0.code == personALang })?.name ?? personALang)")
                }
                .frame(maxWidth: .infinity)

                // Center Language Swap Button
                Button(action: {
                    HapticManager.shared.medium()
                    let performSwap = {
                        swapRotation += 180
                        let tempLang = personALang
                        personALang = personBLang
                        personBLang = tempLang
                        ensureValidVoice(for: speaker1Gender, language: personALang, voiceId: &speaker1VoiceId)
                        ensureValidVoice(for: speaker2Gender, language: personBLang, voiceId: &speaker2VoiceId)
                    }
                    if reduceMotion {
                        performSwap()
                    } else {
                        withAnimation(.spring(response: 0.35, dampingFraction: 0.72)) {
                            performSwap()
                        }
                    }
                }) {
                    ZStack {
                        Circle()
                            .fill(Color.speakitCardSurface)
                            .frame(width: SpeakITSpacing.minTouchTarget, height: SpeakITSpacing.minTouchTarget)
                            .overlay(Circle().stroke(Color.speakitBorder, lineWidth: 1))

                        Image(systemName: "arrow.left.arrow.right")
                            .font(.speakitCaption.weight(.bold))
                            .foregroundColor(Color.speakitAccentText)
                            .rotationEffect(.degrees(reduceMotion ? 0 : swapRotation))
                    }
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Swap speaker languages")

                VStack(spacing: 4) {
                    Button(action: {
                        tempSpeakerName = speaker2Name
                        editingSpeaker = .personB
                        showRenameAlert = true
                    }) {
                        Text(speaker2Name)
                            .font(.speakitCaption.weight(.bold))
                            .foregroundColor(Color.speakitSecondary)
                            .lineLimit(1)
                            .frame(minHeight: SpeakITSpacing.minTouchTarget)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Rename \(speaker2Name)")

                    Menu {
                        ForEach(availableLanguages, id: \.code) { item in
                            Button(action: {
                                HapticManager.shared.selection()
                                personBLang = item.code
                                ensureValidVoice(for: speaker2Gender, language: personBLang, voiceId: &speaker2VoiceId)
                            }) {
                                if personBLang == item.code {
                                    Label(item.name, systemImage: "checkmark")
                                } else {
                                    Text(item.name)
                                }
                            }
                        }
                    } label: {
                        HStack(spacing: 4) {
                            Text(availableLanguages.first(where: { $0.code == personBLang })?.name ?? "English")
                                .font(.speakitCaptionSmall.weight(.semibold))
                                .foregroundColor(Color.speakitTextPrimary)
                                .lineLimit(1)
                            Image(systemName: "chevron.down")
                                .font(.speakitCaptionSmall.weight(.bold))
                                .foregroundColor(Color.speakitTextSecondary)
                        }
                        .padding(.horizontal, 12)
                        .frame(minHeight: SpeakITSpacing.minTouchTarget)
                        .background(Color.speakitSecondary.opacity(0.12))
                        .clipShape(Capsule())
                        .overlay(
                            Capsule().stroke(Color.speakitSecondary.opacity(0.25), lineWidth: 0.5)
                        )
                    }
                    .disabled(liveService.isRecording)
                    .accessibilityLabel("\(speaker2Name) language: \(availableLanguages.first(where: { $0.code == personBLang })?.name ?? personBLang)")
                }
                .frame(maxWidth: .infinity)
            }
        }
        .padding(.horizontal, SpeakITSpacing.screenMargin)
        .padding(.top, 4)
        .padding(.bottom, 12)
    }
    
    private func handleSpeakerTurn(_ speaker: SpeakerSide, lang: String) {
        if liveService.isRecording {
            let lastText = liveService.fullTranscriptText.trimmingCharacters(in: .whitespacesAndNewlines)
            let previousSpeaker = activeSpeaker
            liveService.stopSession()
            if let active = previousSpeaker, !lastText.isEmpty {
                // Deduct remaining character credit for spoken utterance immediately
                appState.recordCharacterUsage(lastText.count)
                
                if let user = appState.currentUser, appState.effectiveRemainingCharacters(for: user) <= 0 {
                    HapticManager.shared.warning()
                    bannerMessage = "Character credits depleted. Please upgrade your plan."
                }
                
                let sourceLang = active == .personA ? personALang : personBLang
                let targetLang = active == .personA ? personBLang : personALang
                let currentGender = active == .personA ? speaker1Gender : speaker2Gender
                let currentVoiceId = active == .personA ? speaker1VoiceId : speaker2VoiceId
                let bubble = ConversationBubble(
                    speakerSide: active,
                    speakerName: active == .personA ? speaker1Name : speaker2Name,
                    speakerLanguage: sourceLang,
                    targetLanguage: targetLang,
                    originalText: lastText,
                    translatedText: "",
                    isTranslating: sourceLang != targetLang,
                    speakerGender: currentGender,
                    speakerVoiceIdentifier: currentVoiceId
                )
                withAnimation(.spring(response: 0.38, dampingFraction: 0.78)) {
                    conversationHistory.append(bubble)
                }
                
                // Automatically translate to the other speaker's language!
                translateBubble(bubbleId: bubble.id, text: lastText, from: sourceLang, to: targetLang)
            }
            activeSpeaker = nil
            
            // If user clicked the other speaker's mic, smoothly transition turn
            if previousSpeaker != speaker {
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.25) {
                    startSpeakerTurn(speaker, lang: lang)
                }
            }
        } else {
            startSpeakerTurn(speaker, lang: lang)
        }
    }
    
    private func startSpeakerTurn(_ speaker: SpeakerSide, lang: String) {
        if !currentUserPlan.allowsLiveTranslation {
            HapticManager.shared.warning()
            appState.showPaywallSheet = true
            bannerMessage = "Face-to-Face Conversation requires Pro Plus."
            return
        }
        if let user = appState.currentUser, appState.effectiveRemainingCharacters(for: user) <= 0 {
            HapticManager.shared.warning()
            appState.showPaywallSheet = true
            bannerMessage = "Character quota exhausted. Please upgrade your plan."
            return
        }
        HapticManager.shared.medium()
        activeSpeaker = speaker
        liveService.languageCode = lang
        // Transcribe cleanly in speaker's native tongue
        liveService.mode = "transcribe"
        liveService.clearTranscript()
        Task {
            await liveService.startSession()
        }
    }
    
    private func translateBubble(bubbleId: UUID, text: String, from sourceLang: String, to targetLang: String) {
        if sourceLang == targetLang {
            if let idx = conversationHistory.firstIndex(where: { $0.id == bubbleId }) {
                conversationHistory[idx].translatedText = text
                conversationHistory[idx].isTranslating = false
            }
            return
        }
        
        Task {
            do {
                struct TranslationRequest: Codable {
                    let text: String
                    let sourceLanguage: String
                    let targetLanguage: String
                }
                
                struct TranslationResponse: Codable {
                    let translatedText: String
                    let sourceLanguage: String?
                }
                
                let req = TranslationRequest(
                    text: text,
                    sourceLanguage: sourceLang,
                    targetLanguage: targetLang
                )
                let reqBody = try JSONEncoder().encode(req)
                let resp: TranslationResponse = try await HTTPClient.shared.request(.translate, method: "POST", body: reqBody)
                
                await MainActor.run {
                    withAnimation(.easeInOut(duration: 0.3)) {
                        if let idx = conversationHistory.firstIndex(where: { $0.id == bubbleId }) {
                            conversationHistory[idx].translatedText = resp.translatedText
                            conversationHistory[idx].isTranslating = false
                            
                            // Deduct remaining character credit for translated text
                            appState.recordCharacterUsage(resp.translatedText.count)
                            
                            let bubble = conversationHistory[idx]
                            // Automatically speak translated text in the listener's language!
                            LocalSpeechSpeaker.shared.speak(
                                text: resp.translatedText,
                                languageCode: targetLang,
                                gender: bubble.speakerGender,
                                voiceIdentifier: bubble.speakerVoiceIdentifier
                            )
                        }
                    }
                }
            } catch {
                await MainActor.run {
                    if let idx = conversationHistory.firstIndex(where: { $0.id == bubbleId }) {
                        conversationHistory[idx].isTranslating = false
                        conversationHistory[idx].translationError = "Translation failed"
                    }
                }
            }
        }
    }
    
    private func retryBubbleTranslation(_ bubble: ConversationBubble) {
        if let idx = conversationHistory.firstIndex(where: { $0.id == bubble.id }) {
            conversationHistory[idx].isTranslating = true
            conversationHistory[idx].translationError = nil
        }
        translateBubble(bubbleId: bubble.id, text: bubble.originalText, from: bubble.speakerLanguage, to: bubble.targetLanguage)
    }
    
    // MARK: - Helper Methods
    private func copyAllTranscript() {
        let text = exportContent
        guard !text.isEmpty else { return }
        UIPasteboard.general.string = text
        HapticManager.shared.medium()
        withAnimation {
            copiedToClipboard = true
            bannerMessage = "Session transcript copied to clipboard."
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.5) {
            withAnimation {
                copiedToClipboard = false
            }
        }
    }
    
    // MARK: - Session Name Generation
    /// Generates a randomized, creative session title when the session name is blank.
    /// Combines an evocative adjective with a conversation-themed noun (e.g. "Echo Pulse", "Summit Talks", "Cosmic Orbit").
    private func generateDefaultSessionName() -> String {
        let adjectives = [
            "Cosmic", "Echo", "Summit", "Velvet", "Zenith", "Atlas", "Horizon",
            "Silver", "Aura", "Solstice", "Morning", "Beacon", "Pinnacle",
            "Nova", "Radiant", "Vibrant", "Quantum", "Cascade", "Crystal", "Golden",
            "Pacific", "Lunar", "Solar", "Amber", "Cedar", "Breeze", "Starlight"
        ]
        let nouns = [
            "Talks", "Pulse", "Dialogue", "Exchange", "Connect", "Sync",
            "Chat", "Orbit", "Session", "Forum", "Bridge", "Stream", "Circle",
            "Huddle", "Nexus", "Converse"
        ]
        let adj = adjectives.randomElement() ?? "Live"
        let noun = nouns.randomElement() ?? "Session"
        return "\(adj) \(noun)"
    }

    private var resolvedSessionTitle: String {
        let trimmed = sessionTitle.trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty ? generateDefaultSessionName() : trimmed
    }
    
    private struct LiveSessionTurnPayload: Codable {
        let turnIndex: Int
        let speakerRole: String
        let speakerName: String
        let sourceLanguage: String
        let originalText: String
        let targetLanguage: String?
        let translatedText: String?
        let characterCount: Int
    }

    private struct SaveLiveSessionPayload: Codable {
        let id: Int64?
        let sessionId: String
        let sessionType: String
        let title: String
        let language: String
        let mode: String
        let durationSeconds: Int
        let transcript: String
        let characterCount: Int
        let turns: [LiveSessionTurnPayload]?
    }

    private func persistCurrentSessionHistory(
        sessionId: Int64? = nil,
        sessionUuid: String? = nil,
        bubbles: [ConversationBubble]? = nil,
        explicitTitle: String? = nil
    ) {
        Task {
            _ = await saveCurrentSessionAsync(
                sessionId: sessionId,
                sessionUuid: sessionUuid,
                bubbles: bubbles,
                explicitTitle: explicitTitle
            )
        }
    }

    @MainActor
    private func saveCurrentSessionAsync(
        sessionId: Int64? = nil,
        sessionUuid: String? = nil,
        bubbles: [ConversationBubble]? = nil,
        explicitTitle: String? = nil
    ) async -> Bool {
        let payload: SaveLiveSessionPayload
        let isConversation = (studioMode == .conversation)

        if isConversation {
            let activeBubbles = bubbles ?? conversationHistory
            guard !activeBubbles.isEmpty else { return false }

            var lines: [String] = []
            for bubble in activeBubbles {
                var entry = "[\(bubble.speakerName)] (\(bubble.speakerLanguage)): \(bubble.originalText)"
                if !bubble.translatedText.isEmpty && bubble.translatedText != bubble.originalText {
                    entry += "\n  ↳ [\(bubble.targetLanguage)]: \(bubble.translatedText)"
                }
                lines.append(entry)
            }
            let fullText = lines.joined(separator: "\n\n")
            guard !fullText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return false }
            if fullText == lastPersistedTranscript { return true }
            if isPersistingSession { return false }

            isPersistingSession = true
            lastPersistedTranscript = fullText

            let totalChars = activeBubbles.reduce(0) { $0 + $1.originalText.count + $1.translatedText.count }
            let turnReqs = activeBubbles.enumerated().map { idx, bubble in
                LiveSessionTurnPayload(
                    turnIndex: idx,
                    speakerRole: bubble.speakerSide == .personA ? "PERSON_A" : "PERSON_B",
                    speakerName: bubble.speakerName,
                    sourceLanguage: bubble.speakerLanguage,
                    originalText: bubble.originalText,
                    targetLanguage: bubble.targetLanguage.isEmpty ? nil : bubble.targetLanguage,
                    translatedText: bubble.translatedText.isEmpty ? nil : bubble.translatedText,
                    characterCount: bubble.originalText.count + bubble.translatedText.count
                )
            }

            payload = SaveLiveSessionPayload(
                id: sessionId ?? currentSessionId,
                sessionId: sessionUuid ?? currentSessionUuid,
                sessionType: "CONVERSATION",
                title: explicitTitle ?? resolvedSessionTitle,
                language: "\(personALang), \(personBLang)",
                mode: "conversation",
                durationSeconds: liveService.elapsedSeconds,
                transcript: fullText,
                characterCount: totalChars,
                turns: turnReqs
            )
        } else {
            let fullText = liveService.fullTranscriptText.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !fullText.isEmpty else { return false }
            if fullText == lastPersistedTranscript { return true }
            if isPersistingSession { return false }

            isPersistingSession = true
            lastPersistedTranscript = fullText

            let lang = liveService.languageCode
            let charCount = fullText.count
            let soloTurn = LiveSessionTurnPayload(
                turnIndex: 0,
                speakerRole: "SOLO",
                speakerName: "Speaker",
                sourceLanguage: lang,
                originalText: fullText,
                targetLanguage: nil,
                translatedText: nil,
                characterCount: charCount
            )

            payload = SaveLiveSessionPayload(
                id: sessionId ?? currentSessionId,
                sessionId: sessionUuid ?? currentSessionUuid,
                sessionType: "SOLO",
                title: explicitTitle ?? "Live Dictation",
                language: lang,
                mode: liveService.mode,
                durationSeconds: liveService.elapsedSeconds,
                transcript: fullText,
                characterCount: charCount,
                turns: [soloTurn]
            )
        }

        do {
            let bodyData = try JSONEncoder().encode(payload)
            struct SessionResp: Codable { let id: Int64?; let sessionId: String?; let message: String? }
            let resp: SessionResp = try await HTTPClient.shared.request(.saveLiveSession, method: "POST", body: bodyData)
            self.isPersistingSession = false
            if let returnedId = resp.id, (!isConversation || self.isConversationSessionStarted) {
                self.currentSessionId = returnedId
                if let returnedUuid = resp.sessionId, !returnedUuid.isEmpty {
                    self.currentSessionUuid = returnedUuid
                }
            }
            appState.isHistoryDirty = true
            await fetchPreviousLiveSessions()
            return true
        } catch {
            self.isPersistingSession = false
            self.lastPersistedTranscript = nil
            return false
        }
    }

    private func fetchPreviousLiveSessions() async {
        await MainActor.run {
            self.isLoadingPreviousSessions = true
            self.previousSessionsError = nil
        }
        do {
            let response: HistoryPageResponse = try await HTTPClient.shared.request(
                .history(page: 0, size: 10, type: "LIVE")
            )
            await MainActor.run {
                self.isLoadingPreviousSessions = false
                self.previousLiveSessions = response.content ?? []
            }
        } catch {
            await MainActor.run {
                self.isLoadingPreviousSessions = false
                self.previousSessionsError = error.userFriendlyMessage
            }
        }
    }
    
    private func continuePreviousSession(_ item: HistoryItem) {
        let turns = item.parsedLiveChatTurns
        let effectiveTurns: [LiveChatTurn]
        if !turns.isEmpty {
            effectiveTurns = turns
        } else if let full = item.fullText, !full.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            effectiveTurns = [
                LiveChatTurn(
                    speakerName: "Speaker 1",
                    speakerLanguage: item.voiceId ?? "hi-IN",
                    originalText: full,
                    targetLanguage: nil,
                    translatedText: nil,
                    isSpeakerA: true
                )
            ]
        } else {
            return
        }
        
        // Track existing session ID and UUID to update in-place rather than creating duplicate entries
        currentSessionId = item.id
        currentSessionUuid = (item.sessionId != nil && !item.sessionId!.isEmpty) ? item.sessionId! : UUID().uuidString
        sessionTitle = item.liveChatTitle
        print("🔄 [LiveTranscriptionView] Continuing previous session: id=\(item.id), sessionId=\(currentSessionUuid), title=\(sessionTitle), turns=\(effectiveTurns.count)")
        speaker1Name = effectiveTurns.first?.speakerName ?? "Speaker 1"
        speaker2Name = effectiveTurns.first(where: { !$0.isSpeakerA })?.speakerName ?? "Speaker 2"
        personALang = effectiveTurns.first?.speakerLanguage ?? "hi-IN"
        personBLang = effectiveTurns.first(where: { !$0.isSpeakerA })?.speakerLanguage ?? "en-IN"
        
        conversationHistory = effectiveTurns.map { turn in
            ConversationBubble(
                speakerSide: turn.isSpeakerA ? .personA : .personB,
                speakerName: turn.speakerName,
                speakerLanguage: turn.speakerLanguage,
                targetLanguage: turn.targetLanguage ?? (turn.isSpeakerA ? personBLang : personALang),
                originalText: turn.originalText,
                translatedText: turn.translatedText ?? ""
            )
        }
        
        // Prevent duplicate saves of the existing transcript
        lastPersistedTranscript = item.fullText
        
        withAnimation {
            isConversationSessionStarted = true
        }
    }
    
    private func formatSeconds(_ seconds: Int) -> String {
        let mins = seconds / 60
        let secs = seconds % 60
        return String(format: "%02d:%02d", mins, secs)
    }
}

#Preview {
    LiveTranscriptionView()
        .environment(AppState.shared)
}

// MARK: - RoundedCornerShape
// Custom Shape used by chat bubbles to apply individual corner radii.
// Speaker A (left): top-left corner is sharp (4pt) to create the "tail" pointing left.
// Speaker B (right): top-right corner is sharp (4pt) to create the "tail" pointing right.
struct RoundedCornerShape: Shape {
    var tl: CGFloat // top-left radius
    var tr: CGFloat // top-right radius
    var bl: CGFloat // bottom-left radius
    var br: CGFloat // bottom-right radius

    func path(in rect: CGRect) -> Path {
        var path = Path()
        let w = rect.size.width
        let h = rect.size.height

        // Clamp radii to half the dimension to avoid overlap
        let tl = min(tl, min(w, h) / 2)
        let tr = min(tr, min(w, h) / 2)
        let bl = min(bl, min(w, h) / 2)
        let br = min(br, min(w, h) / 2)

        path.move(to: CGPoint(x: tl, y: 0))
        path.addLine(to: CGPoint(x: w - tr, y: 0))
        path.addArc(center: CGPoint(x: w - tr, y: tr),
                    radius: tr, startAngle: Angle(degrees: -90),
                    endAngle: Angle(degrees: 0), clockwise: false)
        path.addLine(to: CGPoint(x: w, y: h - br))
        path.addArc(center: CGPoint(x: w - br, y: h - br),
                    radius: br, startAngle: Angle(degrees: 0),
                    endAngle: Angle(degrees: 90), clockwise: false)
        path.addLine(to: CGPoint(x: bl, y: h))
        path.addArc(center: CGPoint(x: bl, y: h - bl),
                    radius: bl, startAngle: Angle(degrees: 90),
                    endAngle: Angle(degrees: 180), clockwise: false)
        path.addLine(to: CGPoint(x: 0, y: tl))
        path.addArc(center: CGPoint(x: tl, y: tl),
                    radius: tl, startAngle: Angle(degrees: 180),
                    endAngle: Angle(degrees: 270), clockwise: false)
        path.closeSubpath()
        return path
    }
}
