//
//  STTStudioView.swift
//  SpeakIT
//
//  Speech-to-Text recording and file import studio matching 04_STT_Record.svg.
//

import SwiftUI
import UniformTypeIdentifiers
import AVFoundation

enum STTMode: String, CaseIterable {
    case live = "Live Microphone"
    case file = "Import File"
}

enum STTProcessingMode: String, CaseIterable {
    case transcribe = "Standard (Transcribe)"
    case translate = "Translate to English"
    case codemix = "Code-mixed (Hinglish)"
    case translit = "Transliterate"
    
    var apiValue: String {
        switch self {
        case .transcribe: return "transcribe"
        case .translate: return "translate"
        case .codemix: return "codemix"
        case .translit: return "translit"
        }
    }
}

struct STTStudioView: View {
    @Environment(AppState.self) private var appState
    
    @State private var selectedMode: STTMode = .live
    @State private var processingMode: STTProcessingMode = .transcribe
    @State private var selectedLanguage: String = "Auto detect"
    @State private var isProcessing: Bool = false
    @State private var showResultSheet: Bool = false
    @State private var showDocumentPicker: Bool = false
    @State private var showPermissionAlert: Bool = false
    @State private var transcriptionResult: TranscriptionResult? = nil
    @State private var errorMessage: String? = nil
    @State private var isPulsing: Bool = false
    @State private var statusDotOpacity: Double = 1.0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    
    private var recordingManager = AudioRecordingManager.shared
    private let supportedLanguages = ["Auto detect", "English (US)", "English (IN)", "Hindi", "Tamil", "Spanish"]
    
    var body: some View {
        ScrollView {
            VStack(spacing: 20) {
                // Title & Quota Header Row
                HStack(alignment: .center) {
                    Text("Transcribe")
                        .font(.speakitTitleLarge)
                        .foregroundColor(Color.speakitTextPrimary)
                    
                    Spacer()
                    
                    // Quota Badge (only shown when user quota is loaded)
                    if let user = appState.currentUser {
                        let remaining = appState.effectiveRemainingCharacters(for: user)
                        SpeakITQuotaBadge(text: "\(remaining.formatted()) left")
                            .accessibilityIdentifier("stt.quota")
                            .accessibilityLabel("\(remaining.formatted()) characters remaining")
                            .contentTransition(.numericText())
                            .animation(reduceMotion ? nil : .easeInOut(duration: 0.25), value: remaining)
                    }
                }
                .padding(.top, 8)
                
                // Native Segmented Mode Switch
                Picker("Recording Source", selection: $selectedMode) {
                    ForEach(STTMode.allCases, id: \.self) { mode in
                        Text(mode.rawValue).tag(mode)
                    }
                }
                .pickerStyle(.segmented)
                .disabled(isProcessing || recordingManager.isRecording)
                .onChange(of: selectedMode) { _, _ in
                    HapticManager.shared.selection()
                }
                
                let currentPlan = appState.currentUser?.effectivePlanType ?? .free
                let isLiveLocked = (selectedMode == .live && !currentPlan.allowsLiveSTT)
                let isFileLocked = (selectedMode == .file && !currentPlan.allowsFileSTT)
                let isMonthlyQuotaExceeded = appState.currentUser.map { appState.isMonthlyQuotaExceeded(for: $0) } ?? false
                
                if isLiveLocked {
                    sttFeatureLockView(
                        title: "Live Microphone requires Pro Plus",
                        description: "Real-time speech transcription with neural audio streaming requires an active Pro Plus subscription.",
                        targetPlan: .proPlus
                    )
                } else if isFileLocked {
                    sttFeatureLockView(
                        title: "Audio File Transcription requires Pro",
                        description: "Transcribe WAV, MP3, and M4A audio recordings on the Pro plan or higher.",
                        targetPlan: .pro
                    )
                } else if isMonthlyQuotaExceeded {
                    sttFeatureLockView(
                        title: "Monthly Character Quota Reached",
                        description: "You have used all monthly characters on your \(currentPlan.displayName) plan. Upgrade to continue transcribing.",
                        targetPlan: currentPlan == .proPlus ? .enterprise : .proPlus
                    )
                } else {
                    if selectedMode == .live {
                        liveRecordingSection
                    } else {
                        fileImportSection
                    }
                    
                    // Native Language Menu
                    Menu {
                        ForEach(supportedLanguages, id: \.self) { lang in
                            Button(action: {
                                HapticManager.shared.selection()
                                selectedLanguage = lang
                            }) {
                                if selectedLanguage == lang {
                                    Label(lang, systemImage: "checkmark")
                                } else {
                                    Text(lang)
                                }
                            }
                        }
                    } label: {
                        HStack {
                            VStack(alignment: .leading, spacing: 4) {
                                Text("Language")
                                    .font(.speakitCaption.weight(.medium))
                                    .foregroundColor(Color.speakitTextSecondary)
                                Text(selectedLanguage)
                                    .font(.speakitHeadline)
                                    .foregroundColor(Color.speakitTextPrimary)
                            }
                            Spacer()
                            Image(systemName: "chevron.up.chevron.down")
                                .font(.speakitSecondary.weight(.semibold))
                                .foregroundColor(Color.speakitTextTertiary)
                        }
                        .padding(16)
                        .frame(minHeight: SpeakITSpacing.minTouchTarget)
                        .background(Color.speakitCardSurface)
                        .cornerRadius(SpeakITSpacing.cardRadius)
                        .overlay(
                            RoundedRectangle(cornerRadius: SpeakITSpacing.cardRadius)
                                .stroke(Color.speakitBorder, lineWidth: 1)
                        )
                    }
                    .accessibilityLabel("Language: \(selectedLanguage)")
                    
                    // Native Processing Mode Menu
                    Menu {
                        ForEach(STTProcessingMode.allCases, id: \.self) { mode in
                            Button(action: {
                                HapticManager.shared.selection()
                                processingMode = mode
                            }) {
                                if processingMode == mode {
                                    Label(mode.rawValue, systemImage: "checkmark")
                                } else {
                                    Text(mode.rawValue)
                                }
                            }
                        }
                    } label: {
                        HStack {
                            VStack(alignment: .leading, spacing: 4) {
                                Text("Processing Mode")
                                    .font(.speakitCaption.weight(.medium))
                                    .foregroundColor(Color.speakitTextSecondary)
                                Text(processingMode.rawValue)
                                    .font(.speakitHeadline)
                                    .foregroundColor(Color.speakitTextPrimary)
                                    .multilineTextAlignment(.leading)
                            }
                            Spacer()
                            Image(systemName: "chevron.up.chevron.down")
                                .font(.speakitSecondary.weight(.semibold))
                                .foregroundColor(Color.speakitTextTertiary)
                        }
                        .padding(16)
                        .frame(minHeight: SpeakITSpacing.minTouchTarget)
                        .background(Color.speakitCardSurface)
                        .cornerRadius(SpeakITSpacing.cardRadius)
                        .overlay(
                            RoundedRectangle(cornerRadius: SpeakITSpacing.cardRadius)
                                .stroke(Color.speakitBorder, lineWidth: 1)
                        )
                    }
                    .accessibilityLabel("Processing mode: \(processingMode.rawValue)")
                    
                    // Stop & Transcribe Button while actively recording
                    if selectedMode == .live && recordingManager.isRecording {
                        SpeakITButton(
                            title: "Stop & Transcribe",
                            style: .primary,
                            isLoading: false
                        ) {
                            stopAndTranscribe()
                        }
                        .accessibilityIdentifier("stt.stop")
                        .padding(.top, 8)
                    }

                    // Transcription Progress Card (Live & File Import)
                    if isProcessing {
                        HStack(spacing: 12) {
                            ProgressView()
                                .tint(Color.speakitPrimary)
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Transcribing audio…")
                                    .font(.speakitSecondary.weight(.semibold))
                                    .foregroundColor(Color.speakitTextPrimary)
                                Text("\(selectedLanguage) • \(processingMode.rawValue)")
                                    .font(.speakitCaption)
                                    .foregroundColor(Color.speakitTextSecondary)
                            }
                            Spacer()
                        }
                        .padding(16)
                        .background(Color.speakitCardSurface)
                        .cornerRadius(SpeakITSpacing.cardRadius)
                        .overlay(
                            RoundedRectangle(cornerRadius: SpeakITSpacing.cardRadius)
                                .stroke(Color.speakitPrimary.opacity(0.3), lineWidth: 1)
                        )
                    }
                }
            }
            .padding(.horizontal, SpeakITSpacing.screenMargin)
            .padding(.bottom, 24)
        }
        .background(Color.speakitScreenBackground.ignoresSafeArea())
        .onChange(of: recordingManager.isRecording) { _, isRecording in
            if isRecording && !reduceMotion {
                withAnimation(.easeInOut(duration: 1.2).repeatForever(autoreverses: false)) {
                    isPulsing = true
                }
                withAnimation(.easeInOut(duration: 0.8).repeatForever(autoreverses: true)) {
                    statusDotOpacity = 0.3
                }
            } else {
                isPulsing = false
                statusDotOpacity = 1.0
            }
        }
        .sheet(isPresented: $showResultSheet) {
            if let result = transcriptionResult {
                TranscriptionResultSheet(result: result)
            }
        }
        .sheet(isPresented: $showDocumentPicker) {
            AudioDocumentPicker { url in
                processImportedAudio(fileURL: url)
            }
        }
        .alert("Microphone Access Required", isPresented: $showPermissionAlert) {
            Button("Cancel", role: .cancel) {}
            Button("Settings") {
                if let settingsURL = URL(string: UIApplication.openSettingsURLString) {
                    UIApplication.shared.open(settingsURL)
                }
            }
        } message: {
            Text("SpeakIT needs microphone access to record and transcribe your voice. Please enable it in Settings.")
        }
        .speakITToast(message: $errorMessage, style: .error, bottomPadding: 16)
    }
    
    // MARK: - Live Recording Subview
    @ViewBuilder
    private var liveRecordingSection: some View {
        VStack(spacing: 18) {
            // Live Status Header
            HStack(spacing: 6) {
                if recordingManager.isRecording {
                    Image(systemName: "record.circle.fill")
                        .font(.speakitCaptionSmall)
                        .foregroundColor(Color.speakitDestructive)
                        .opacity(statusDotOpacity)
                        .accessibilityHidden(true)
                }
                
                Text(recordingManager.isRecording ? "Recording audio" : "Ready to record")
                    .font(.speakitCaption.weight(.semibold))
                    .foregroundColor(recordingManager.isRecording ? Color.speakitDestructive : Color.speakitTextSecondary)
            }
            .padding(.top, 4)
            
            // Dynamic Waveform Visualizer
            SpeakITRecordingVisualizer(
                amplitudes: recordingManager.amplitudes,
                isRecording: recordingManager.isRecording
            )
            .frame(height: 48)
            .padding(.vertical, 4)
            
            // Apple Voice Memos Shutter / Record Button
            recordShutterButton
            
            // Large Monospaced Timer Display
            VStack(spacing: 4) {
                Text(formatTimer(recordingManager.elapsedTime))
                    .font(.speakitTimer)
                    .foregroundColor(Color.speakitTextPrimary)
                
                Text(recordingManager.isRecording ? "Listening to your speech…" : "Tap button to start recording")
                    .font(.speakitSecondary)
                    .foregroundColor(Color.speakitTextSecondary)
            }
            .padding(.bottom, 4)
        }
        .padding(.vertical, 20)
        .padding(.horizontal, 16)
        .frame(maxWidth: .infinity)
        .background(Color.speakitCardSurface)
        .cornerRadius(SpeakITSpacing.cardRadius)
        .overlay(
            RoundedRectangle(cornerRadius: SpeakITSpacing.cardRadius)
                .stroke(recordingManager.isRecording ? Color.speakitDestructive.opacity(0.3) : Color.speakitBorder, lineWidth: 1)
        )
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.25), value: recordingManager.isRecording)
        .padding(.vertical, 8)
    }
    
    // MARK: - iOS Voice Memos Shutter Button
    private var recordShutterButton: some View {
        Button(action: {
            toggleRecording()
        }) {
            ZStack {
                // Expanding concentric acoustic halo during recording
                if recordingManager.isRecording && !reduceMotion {
                    Circle()
                        .stroke(Color.speakitDestructive.opacity(0.3), lineWidth: 2)
                        .frame(width: 82, height: 82)
                        .scaleEffect(isPulsing ? 1.28 : 0.96)
                        .opacity(isPulsing ? 0.0 : 0.8)
                }
                
                // Outer ring with Apple Voice Memos gap
                Circle()
                    .stroke(
                        recordingManager.isRecording ? Color.speakitDestructive.opacity(0.6) : Color.speakitBorder,
                        lineWidth: 3
                    )
                    .frame(width: 76, height: 76)
                
                // Inner button morphing between Circle (idle) and Squircle (recording)
                RoundedRectangle(
                    cornerRadius: recordingManager.isRecording ? 8 : 29,
                    style: .continuous
                )
                .fill(recordingManager.isRecording ? Color.speakitDestructive : Color.speakitPrimary)
                .frame(
                    width: recordingManager.isRecording ? 28 : 58,
                    height: recordingManager.isRecording ? 28 : 58
                )
            }
            .frame(width: 96, height: 96)
        }
        .buttonStyle(.plain)
        .disabled(isProcessing)
        .accessibilityLabel(recordingManager.isRecording ? "Stop recording" : "Start recording")
        .accessibilityIdentifier("stt.record")
        .animation(reduceMotion ? nil : .spring(response: 0.35, dampingFraction: 0.65), value: recordingManager.isRecording)
    }
    
    // MARK: - File Import Subview
    @ViewBuilder
    private var fileImportSection: some View {
        VStack(spacing: 16) {
            Button(action: {
                showDocumentPicker = true
            }) {
                VStack(spacing: 12) {
                    Image(systemName: "arrow.up.doc.fill")
                        .font(.speakitTitleLarge)
                        .foregroundColor(Color.speakitAccentText)
                        .accessibilityHidden(true)
                    
                    Text("Choose Audio File")
                        .font(.speakitHeadline)
                        .foregroundColor(Color.speakitTextPrimary)
                    
                    Text("MP3, M4A, WAV up to 25MB")
                        .font(.speakitCaption)
                        .foregroundColor(Color.speakitTextSecondary)
                }
                .frame(maxWidth: .infinity, minHeight: 180)
                .padding(.vertical, 20)
                .background(Color.speakitCardSurface)
                .cornerRadius(SpeakITSpacing.cardRadius)
                .overlay(
                    RoundedRectangle(cornerRadius: SpeakITSpacing.cardRadius)
                        .strokeBorder(style: StrokeStyle(lineWidth: 1.5, dash: [6]))
                        .foregroundColor(Color.speakitBorder)
                )
            }
            .buttonStyle(.plain)
            .disabled(isProcessing)
            .accessibilityIdentifier("stt.import")
        }
        .padding(.vertical, 16)
    }
    
    // MARK: - Recording Actions
    private func toggleRecording() {
        HapticManager.shared.heavy()
        if recordingManager.isRecording {
            stopAndTranscribe()
        } else {
            Task { @MainActor in
                let success = await recordingManager.startRecording()
                if !success {
                    self.showPermissionAlert = true
                }
            }
        }
    }
    
    private var apiLanguageCode: String {
        switch selectedLanguage {
        case "English (US)": return "en-US"
        case "English (IN)": return "en-IN"
        case "Hindi": return "hi-IN"
        case "Tamil": return "ta-IN"
        case "Spanish": return "es-ES"
        default: return "auto"
        }
    }

    private func stopAndTranscribe() {
        let fallbackDuration = recordingManager.elapsedTime
        guard let fileURL = recordingManager.stopRecording() else { return }
        let exactMeasuredDuration = max(recordingManager.lastRecordedDuration, fallbackDuration)
        
        isProcessing = true
        errorMessage = nil
        
        Task {
            do {
                let audioData = try Data(contentsOf: fileURL)
                
                struct STTApiResponse: Codable {
                    let transcript: String?
                    let text: String?
                    let language: String?
                    let duration: Double?
                    let provider: String?
                    let transliteration: String?
                    let mode: String?
                    
                    var outputText: String? {
                        let candidate = (transcript ?? text)?.trimmingCharacters(in: .whitespacesAndNewlines)
                        return (candidate?.isEmpty == false) ? candidate : nil
                    }
                }
                
                let response: STTApiResponse = try await HTTPClient.shared.uploadMultipart(
                    .transcribeLive,
                    fileData: audioData,
                    fileName: "recording.m4a",
                    mimeType: "audio/m4a",
                    fieldName: "file",
                    additionalFields: [
                        "language": apiLanguageCode,
                        "mode": processingMode.apiValue
                    ]
                )
                
                guard let resultText = response.outputText else {
                    await MainActor.run {
                        self.isProcessing = false
                        self.errorMessage = "No speech was detected in your recording. Speak clearly and try again."
                        HapticManager.shared.error()
                    }
                    return
                }
                let words = resultText.split(separator: " ").count
                
                // Prioritize positive API duration, or fallback to exact locally measured audio duration
                let apiDuration = response.duration ?? 0.0
                let finalDuration = (apiDuration > 0.05) ? apiDuration : exactMeasuredDuration
                let finalSeconds = max(1, Int(round(finalDuration)))
                
                await MainActor.run {
                    self.isProcessing = false
                    self.transcriptionResult = TranscriptionResult(
                        text: resultText,
                        language: response.language ?? "en-IN",
                        durationSeconds: finalSeconds,
                        wordCount: words,
                        timestamp: "Today, \(Date().formatted(date: .omitted, time: .shortened))",
                        translatedText: nil,
                        transliteration: response.transliteration,
                        mode: response.mode ?? self.processingMode.apiValue,
                        originalAudioURL: fileURL
                    )
                    HapticManager.shared.success()
                    self.showResultSheet = true
                }
            } catch {
                await MainActor.run {
                    self.isProcessing = false
                    if case APIError.forbidden = error {
                        self.errorMessage = "Live microphone transcription requires Pro Plus."
                        self.appState.showPaywallSheet = true
                        HapticManager.shared.warning()
                    } else if case APIError.networkError = error,
                              ProcessInfo.processInfo.arguments.contains("-mockAuth") {
                        self.transcriptionResult = TranscriptionResult.sample
                        self.transcriptionResult?.originalAudioURL = fileURL
                        HapticManager.shared.success()
                        self.showResultSheet = true
                    } else {
                        self.errorMessage = error.userFriendlyMessage
                        HapticManager.shared.error()
                    }
                }
            }
        }
    }
    
    private func processImportedAudio(fileURL: URL) {
        let fileDuration = (try? AVAudioPlayer(contentsOf: fileURL))?.duration ?? 0.0
        isProcessing = true
        errorMessage = nil
        
        Task {
            do {
                let audioData = try Data(contentsOf: fileURL)
                
                struct STTApiResponse: Codable {
                    let transcript: String?
                    let text: String?
                    let language: String?
                    let duration: Double?
                    let provider: String?
                    let transliteration: String?
                    let mode: String?
                    
                    var outputText: String? {
                        let candidate = (transcript ?? text)?.trimmingCharacters(in: .whitespacesAndNewlines)
                        return (candidate?.isEmpty == false) ? candidate : nil
                    }
                }
                
                let rawExt = fileURL.pathExtension.lowercased()
                let uploadMimeType: String
                switch rawExt {
                case "mp3": uploadMimeType = "audio/mpeg"
                case "wav": uploadMimeType = "audio/wav"
                case "ogg": uploadMimeType = "audio/ogg"
                case "webm": uploadMimeType = "audio/webm"
                default: uploadMimeType = "audio/m4a"
                }
                
                let response: STTApiResponse = try await HTTPClient.shared.uploadMultipart(
                    .transcribeFile,
                    fileData: audioData,
                    fileName: fileURL.lastPathComponent,
                    mimeType: uploadMimeType,
                    fieldName: "file",
                    additionalFields: [
                        "language": apiLanguageCode,
                        "mode": processingMode.apiValue
                    ]
                )
                
                guard let resultText = response.outputText else {
                    await MainActor.run {
                        self.isProcessing = false
                        self.errorMessage = "No speech was detected in the imported audio file."
                        HapticManager.shared.error()
                    }
                    return
                }
                let words = resultText.split(separator: " ").count
                
                let apiDuration = response.duration ?? 0.0
                let finalDuration = (apiDuration > 0.05) ? apiDuration : (fileDuration > 0.05 ? fileDuration : 15.0)
                let finalSeconds = max(1, Int(round(finalDuration)))
                
                await MainActor.run {
                    self.isProcessing = false
                    self.transcriptionResult = TranscriptionResult(
                        text: resultText,
                        language: response.language ?? "en-IN",
                        durationSeconds: finalSeconds,
                        wordCount: words,
                        timestamp: "Today, \(Date().formatted(date: .omitted, time: .shortened))",
                        translatedText: nil,
                        transliteration: response.transliteration,
                        mode: response.mode ?? self.processingMode.apiValue,
                        originalAudioURL: fileURL
                    )
                    HapticManager.shared.success()
                    self.showResultSheet = true
                }
            } catch {
                await MainActor.run {
                    self.isProcessing = false
                    if case APIError.forbidden = error {
                        self.errorMessage = "Audio file transcription requires Pro or higher."
                        self.appState.showPaywallSheet = true
                        HapticManager.shared.warning()
                    } else if case APIError.networkError = error,
                              ProcessInfo.processInfo.arguments.contains("-mockAuth") {
                        self.transcriptionResult = TranscriptionResult.sample
                        HapticManager.shared.success()
                        self.showResultSheet = true
                    } else {
                        self.errorMessage = error.userFriendlyMessage
                        HapticManager.shared.error()
                    }
                }
            }
        }
    }
    
    @ViewBuilder
    private func sttFeatureLockView(title: String, description: String, targetPlan: PlanType) -> some View {
        VStack(spacing: 16) {
            ZStack {
                Circle()
                    .fill(Color.speakitBadgeBackground)
                    .frame(width: 64, height: 64)
                
                Image(systemName: "lock.fill")
                    .font(.speakitTitleSection)
                    .foregroundColor(Color.speakitAccentText)
            }
            .padding(.top, 8)
            .accessibilityHidden(true)
            
            VStack(spacing: 6) {
                Text(title)
                    .font(.speakitHeadline)
                    .foregroundColor(Color.speakitTextPrimary)
                    .multilineTextAlignment(.center)
                
                Text(description)
                    .font(.speakitSecondary)
                    .foregroundColor(Color.speakitTextSecondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 16)
            }
            
            SpeakITButton(
                title: "Upgrade to \(targetPlan.displayName)",
                icon: "arrow.up.circle.fill",
                style: .primary
            ) {
                appState.showPaywallSheet = true
            }
            .padding(.top, 4)
        }
        .padding(20)
        .frame(maxWidth: .infinity)
        .background(Color.speakitCardSurface)
        .cornerRadius(SpeakITSpacing.cardRadius)
        .overlay(
            RoundedRectangle(cornerRadius: SpeakITSpacing.cardRadius)
                .stroke(Color.speakitBorder, lineWidth: 1)
        )
        .padding(.vertical, 8)
    }
    
    private func formatTimer(_ time: TimeInterval) -> String {
        let minutes = Int(time) / 60
        let seconds = Int(time) % 60
        return String(format: "%02d:%02d", minutes, seconds)
    }
}

// UIDocumentPickerViewController wrapper
struct AudioDocumentPicker: UIViewControllerRepresentable {
    let onPick: (URL) -> Void
    
    func makeUIViewController(context: Context) -> UIDocumentPickerViewController {
        let picker = UIDocumentPickerViewController(forOpeningContentTypes: [.audio, .mp3, .mpeg4Audio], asCopy: true)
        picker.delegate = context.coordinator
        return picker
    }
    
    func updateUIViewController(_ uiViewController: UIDocumentPickerViewController, context: Context) {}
    
    func makeCoordinator() -> Coordinator {
        Coordinator(onPick: onPick)
    }
    
    class Coordinator: NSObject, UIDocumentPickerDelegate {
        let onPick: (URL) -> Void
        init(onPick: @escaping (URL) -> Void) { self.onPick = onPick }
        
        func documentPicker(_ controller: UIDocumentPickerViewController, didPickDocumentsAt urls: [URL]) {
            if let first = urls.first {
                onPick(first)
            }
        }
    }
}

#Preview {
    STTStudioView()
        .environment(AppState.shared)
}
