//
//  TranscriptionResultSheet.swift
//  SpeakIT
//
//  Transcription result and translation sheet matching 05_Transcription_Result.svg.
//  Includes language name display, translation target language picker,
//  and merged Sarvam & ElevenLabs voice selector with gender and language filtering.
//

import SwiftUI

private struct ShareExportItem: Identifiable {
    let id = UUID()
    let content: String
}

struct TranscriptionResultSheet: View {
    @State var result: TranscriptionResult
    @Environment(\.dismiss) private var dismiss
    
    // Translation state
    @State private var selectedTargetLanguage: TranslationLanguage = LanguageHelper.supportedTranslationLanguages[1] // Default Hindi
    @State private var isTranslating: Bool = false
    @State private var translationError: String? = nil
    
    // Voice & TTS State
    @State private var voices: [Voice] = Voice.samples
    @State private var selectedVoice: Voice = Voice.samples.first(where: { $0.languageCode == "hi-IN" }) ?? Voice.samples[0]
    @State private var selectedGender: String = "ALL" // "ALL", "FEMALE", "MALE"
    @State private var isSynthesizingTranslation: Bool = false
    @State private var isSynthesizingOriginal: Bool = false
    @State private var showCopiedOriginalToast: Bool = false
    @State private var showCopiedTranslationToast: Bool = false
    @State private var shareItem: ShareExportItem? = nil
    @State private var synthesisError: String? = nil
    
    private var playerManager = AudioPlayerManager.shared
    
    init(result: TranscriptionResult) {
        self._result = State(initialValue: result)
    }
    
    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    // Metadata Bar (Clean human-readable language name, duration, words)
                    HStack {
                        HStack(spacing: 4) {
                            Image(systemName: "waveform")
                                .font(.speakitCaptionSmall.weight(.bold))
                            Text(result.displayLanguage)
                                .font(.speakitCaptionSmall.weight(.bold))
                        }
                        .foregroundColor(Color.speakitAccentText)
                        
                        Spacer()
                        
                        Text(result.formattedDuration)
                            .font(.speakitCaptionSmall.weight(.semibold))
                            .foregroundColor(Color.speakitTextSecondary)
                        
                        Spacer()
                        
                        Text("\(result.wordCount) words")
                            .font(.speakitCaptionSmall.weight(.semibold).monospacedDigit())
                            .foregroundColor(Color.speakitTextSecondary)
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 10)
                    .frame(minHeight: 36)
                    .background(Color.speakitCardSurface)
                    .clipShape(Capsule())
                    .overlay(Capsule().stroke(Color.speakitBorder, lineWidth: 1))
                    .padding(.top, 8)
                    
                    // Original Transcribed Text Card
                    VStack(alignment: .leading, spacing: 14) {
                        HStack {
                            Text("Original Transcript")
                                .font(.speakitCaption.weight(.semibold))
                                .foregroundColor(Color.speakitTextSecondary)
                            
                            Spacer()
                            
                            // Copy original button
                            Button(action: {
                                UIPasteboard.general.string = result.text
                                HapticManager.shared.light()
                                showCopiedOriginalToast = true
                                DispatchQueue.main.asyncAfter(deadline: .now() + 2) {
                                    showCopiedOriginalToast = false
                                }
                            }) {
                                HStack(spacing: 4) {
                                    Image(systemName: showCopiedOriginalToast ? "checkmark" : "doc.on.doc")
                                    Text(showCopiedOriginalToast ? "Copied" : "Copy")
                                }
                                .font(.speakitCaption.weight(.semibold))
                                .foregroundColor(Color.speakitAccentText)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .frame(minHeight: SpeakITSpacing.minTouchTarget)
                                .background(Color.speakitBadgeBackground)
                                .clipShape(Capsule())
                            }
                            .accessibilityLabel("Copy original transcript")

                            // Export format picker menu
                            Menu {
                                Button(action: { exportTranscript(format: "SRT") }) {
                                    Label("SubRip Subtitle (.srt)", systemImage: "captions.bubble")
                                }
                                Button(action: { exportTranscript(format: "VTT") }) {
                                    Label("WebVTT Subtitle (.vtt)", systemImage: "film")
                                }
                                Button(action: { exportTranscript(format: "MARKDOWN") }) {
                                    Label("Markdown (.md)", systemImage: "doc.text")
                                }
                                Button(action: { exportTranscript(format: "TXT") }) {
                                    Label("Plain Text (.txt)", systemImage: "doc.plaintext")
                                }
                            } label: {
                                HStack(spacing: 4) {
                                    Image(systemName: "square.and.arrow.up")
                                    Text("Export")
                                }
                                .font(.speakitCaption.weight(.semibold))
                                .foregroundColor(Color.speakitAccentText)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .frame(minHeight: SpeakITSpacing.minTouchTarget)
                                .background(Color.speakitBadgeBackground)
                                .clipShape(Capsule())
                            }
                            .accessibilityLabel("Export transcript")
                        }
                        
                        Text(result.text)
                            .font(.speakitBody)
                            .foregroundColor(Color.speakitTextPrimary)
                            .lineSpacing(5)
                            .textSelection(.enabled)
                        
                        if let translit = result.transliteration, !translit.isEmpty, translit != result.text {
                            VStack(alignment: .leading, spacing: 6) {
                                Text("Transliteration (Romanized)")
                                    .font(.speakitCaptionSmall.weight(.semibold))
                                    .foregroundColor(Color.speakitTextTertiary)
                                Text(translit)
                                    .font(.speakitSecondary)
                                    .italic()
                                    .foregroundColor(Color.speakitTextSecondary)
                                    .textSelection(.enabled)
                            }
                            .padding(10)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(Color.speakitBadgeBackground.opacity(0.4))
                            .cornerRadius(8)
                        }
                        
                        HStack {
                            Text(result.timestamp)
                                .font(.speakitCaptionSmall.weight(.medium))
                                .foregroundColor(Color.speakitTextTertiary)
                            
                            Spacer()
                            
                            // Listen to original transcript (TTS synthesize)
                            Button(action: {
                                speakOriginalTranscript()
                            }) {
                                HStack(spacing: 5) {
                                    if isSynthesizingOriginal {
                                        ProgressView().scaleEffect(0.75)
                                    } else {
                                        Image(systemName: "speaker.wave.2.fill")
                                    }
                                    Text(isSynthesizingOriginal ? "Generating…" : "Listen")
                                }
                                .font(.speakitCaption.weight(.bold))
                                .foregroundColor(Color.speakitAccentText)
                                .padding(.horizontal, 12)
                                .frame(minHeight: SpeakITSpacing.minTouchTarget)
                                .background(Color.speakitBadgeBackground)
                                .cornerRadius(10)
                            }
                            .disabled(isSynthesizingOriginal)
                            .accessibilityLabel("Listen to original transcript")
                        }
                    }
                    .padding(18)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color.speakitCardSurface)
                    .cornerRadius(SpeakITSpacing.cardRadius)
                    .overlay(
                        RoundedRectangle(cornerRadius: SpeakITSpacing.cardRadius)
                            .stroke(Color.speakitBorder, lineWidth: 1)
                    )
                    
                    // Translation & Voice Controls Section
                    VStack(alignment: .leading, spacing: 14) {
                        Text("Translate & Speak")
                            .font(.speakitCaption.weight(.semibold))
                            .foregroundColor(Color.speakitTextSecondary)
                        
                        // Target Language Menu
                        Menu {
                            ForEach(LanguageHelper.supportedTranslationLanguages) { lang in
                                Button(action: {
                                    HapticManager.shared.selection()
                                    selectedTargetLanguage = lang
                                    updateSelectedVoiceForLanguage(lang)
                                }) {
                                    if selectedTargetLanguage.code == lang.code {
                                        Label(lang.name, systemImage: "checkmark")
                                    } else {
                                        Text(lang.name)
                                    }
                                }
                            }
                        } label: {
                            HStack(spacing: 8) {
                                Image(systemName: "globe")
                                    .font(.speakitSecondary.weight(.semibold))
                                Text("Target Language: \(selectedTargetLanguage.name)")
                                    .font(.speakitSecondary.weight(.semibold))
                                Spacer()
                                Image(systemName: "chevron.up.chevron.down")
                                    .font(.speakitCaption.weight(.semibold))
                            }
                            .padding(.horizontal, 14)
                            .frame(maxWidth: .infinity, minHeight: SpeakITSpacing.minTouchTarget)
                            .background(Color.speakitBadgeBackground)
                            .foregroundColor(Color.speakitAccentText)
                            .cornerRadius(10)
                        }
                        
                        // Native Gender Filter Segmented Picker
                        Picker("Voice Gender", selection: $selectedGender) {
                            Text("All").tag("ALL")
                            Text("Female").tag("FEMALE")
                            Text("Male").tag("MALE")
                        }
                        .pickerStyle(.segmented)
                        .onChange(of: selectedGender) { _, _ in
                            HapticManager.shared.selection()
                            ensureValidSelectedVoice()
                        }
                        
                        // Native Narrator Voice Menu
                        Menu {
                            Section("Matching \(selectedTargetLanguage.name) Voices") {
                                ForEach(filteredVoices) { voice in
                                    Button(action: {
                                        HapticManager.shared.selection()
                                        selectedVoice = voice
                                    }) {
                                        let label = "\(voice.name) (\(voice.engineDisplayName) • \(voice.gender.capitalized))"
                                        if selectedVoice.id == voice.id {
                                            Label(label, systemImage: "checkmark")
                                        } else {
                                            Text(label)
                                        }
                                    }
                                }
                            }
                            if filteredVoices.count < voices.count {
                                let otherVoices = voices.filter { v in
                                    selectedGender == "ALL" || v.gender.uppercased() == selectedGender
                                }
                                Section("All Voices") {
                                    ForEach(otherVoices) { voice in
                                        Button(action: {
                                            HapticManager.shared.selection()
                                            selectedVoice = voice
                                        }) {
                                            let label = "\(voice.name) (\(voice.languageName) • \(voice.engineDisplayName))"
                                            if selectedVoice.id == voice.id {
                                                Label(label, systemImage: "checkmark")
                                            } else {
                                                Text(label)
                                            }
                                        }
                                    }
                                }
                            }
                        } label: {
                            HStack(spacing: 8) {
                                Image(systemName: "person.wave.2.fill")
                                    .font(.speakitSecondary.weight(.semibold))
                                    .foregroundColor(Color.speakitAccentText)
                                
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Voice Narrator")
                                        .font(.speakitCaptionSmall.weight(.medium))
                                        .foregroundColor(Color.speakitTextSecondary)
                                    Text("\(selectedVoice.name) (\(selectedVoice.engineDisplayName) • \(selectedVoice.gender.capitalized))")
                                        .font(.speakitSecondary.weight(.bold))
                                        .foregroundColor(Color.speakitTextPrimary)
                                        .multilineTextAlignment(.leading)
                                }
                                
                                Spacer()
                                
                                Image(systemName: "chevron.up.chevron.down")
                                    .font(.speakitCaption.weight(.semibold))
                                    .foregroundColor(Color.speakitTextTertiary)
                            }
                            .padding(12)
                            .frame(minHeight: SpeakITSpacing.minTouchTarget)
                            .background(Color.speakitCardSurface)
                            .cornerRadius(12)
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.speakitBorder, lineWidth: 1))
                        }
                        .accessibilityLabel("Voice narrator: \(selectedVoice.name)")
                        
                        // Translate Button
                        SpeakITButton(
                            title: isTranslating ? "Translating…" : "Translate to \(selectedTargetLanguage.name)",
                            icon: "arrow.triangle.2.circlepath",
                            style: .primary,
                            isLoading: isTranslating,
                            isEnabled: !isTranslating
                        ) {
                            performTranslation()
                        }
                        
                        // Translation / Synthesis Error Message
                        if let error = translationError {
                            Text(error)
                                .font(.speakitCaption.weight(.medium))
                                .foregroundColor(Color.speakitDestructive)
                        }
                        if let synthErr = synthesisError {
                            Text(synthErr)
                                .font(.speakitCaption.weight(.medium))
                                .foregroundColor(Color.speakitDestructive)
                        }
                        
                        // Translated Text Display & Speech Controls
                        if let translated = result.translatedText {
                            VStack(alignment: .leading, spacing: 10) {
                                Divider()
                                    .padding(.vertical, 4)
                                
                                HStack {
                                    Text("\(selectedTargetLanguage.name) Translation")
                                        .font(.speakitCaption.weight(.bold))
                                        .foregroundColor(Color.speakitAccentText)
                                    
                                    Spacer()
                                    
                                    // Copy translated button
                                    Button(action: {
                                        UIPasteboard.general.string = translated
                                        HapticManager.shared.light()
                                        showCopiedTranslationToast = true
                                        DispatchQueue.main.asyncAfter(deadline: .now() + 2) {
                                            showCopiedTranslationToast = false
                                        }
                                    }) {
                                        HStack(spacing: 4) {
                                            Image(systemName: showCopiedTranslationToast ? "checkmark" : "doc.on.doc")
                                            Text(showCopiedTranslationToast ? "Copied" : "Copy")
                                        }
                                        .font(.speakitCaption.weight(.semibold))
                                        .foregroundColor(Color.speakitAccentText)
                                        .padding(.horizontal, 12)
                                        .frame(minHeight: SpeakITSpacing.minTouchTarget)
                                        .background(Color.speakitBadgeBackground)
                                        .clipShape(Capsule())
                                    }
                                    .accessibilityLabel("Copy translated text")
                                }
                                
                                Text(translated)
                                    .font(.speakitBody)
                                    .foregroundColor(Color.speakitTextPrimary)
                                    .lineSpacing(5)
                                    .textSelection(.enabled)
                                
                                // Listen to Translated Text Button
                                HStack {
                                    Spacer()
                                    Button(action: {
                                        speakTranslatedText(translated)
                                    }) {
                                        HStack(spacing: 6) {
                                            if isSynthesizingTranslation {
                                                ProgressView()
                                                    .tint(.white)
                                                    .scaleEffect(0.8)
                                            } else {
                                                Image(systemName: "speaker.wave.3.fill")
                                                    .font(.speakitCaption.weight(.bold))
                                            }
                                            Text(isSynthesizingTranslation ? "Synthesizing…" : "Listen with \(selectedVoice.name)")
                                                .font(.speakitCaption.weight(.bold))
                                        }
                                        .foregroundColor(.white)
                                        .padding(.horizontal, 16)
                                        .frame(minHeight: SpeakITSpacing.minTouchTarget)
                                        .background(Color.speakitPrimary)
                                        .cornerRadius(10)
                                    }
                                    .disabled(isSynthesizingTranslation)
                                }
                                .padding(.top, 4)
                            }
                        }
                    }
                    .padding(18)
                    .background(Color.speakitCardSurface)
                    .cornerRadius(SpeakITSpacing.cardRadius)
                    .overlay(
                        RoundedRectangle(cornerRadius: SpeakITSpacing.cardRadius)
                            .stroke(Color.speakitBorder, lineWidth: 1)
                    )
                    
                    // Original Audio Replay Card (if recorded file exists)
                    if let audioURL = result.originalAudioURL {
                        let isPlayingThis = playerManager.isPlaying && playerManager.currentAudioURL == audioURL
                        VStack(alignment: .leading, spacing: 12) {
                            Text("Recorded Audio")
                                .font(.speakitCaption.weight(.semibold))
                                .foregroundColor(Color.speakitTextSecondary)
                            
                            HStack(spacing: 14) {
                                Button(action: {
                                    HapticManager.shared.medium()
                                    if playerManager.currentAudioURL == audioURL {
                                        playerManager.togglePlayPause()
                                    } else {
                                        playerManager.loadAndPlay(url: audioURL, title: "Voice Memo", subtitle: "\(result.formattedDuration) recorded")
                                    }
                                }) {
                                    ZStack {
                                        Circle()
                                            .fill(Color.speakitPrimary)
                                            .frame(width: SpeakITSpacing.minTouchTarget, height: SpeakITSpacing.minTouchTarget)
                                        
                                        Image(systemName: isPlayingThis ? "pause.fill" : "play.fill")
                                            .font(.speakitCaption.weight(.bold))
                                            .foregroundColor(.white)
                                            .offset(x: isPlayingThis ? 0 : 1)
                                    }
                                }
                                .accessibilityLabel(isPlayingThis ? "Pause recorded audio" : "Play recorded audio")
                                
                                Text("\(result.formattedDuration) recorded")
                                    .font(.speakitSecondary.weight(.medium))
                                    .foregroundColor(Color.speakitTextPrimary)
                                
                                Spacer()
                            }
                        }
                        .padding(18)
                        .background(Color.speakitCardSurface)
                        .cornerRadius(SpeakITSpacing.cardRadius)
                        .overlay(
                            RoundedRectangle(cornerRadius: SpeakITSpacing.cardRadius)
                                .stroke(Color.speakitBorder, lineWidth: 1)
                        )
                    }
                }
                .padding(.horizontal, SpeakITSpacing.screenMargin)
                .padding(.bottom, 24)
            }
            .background(Color.speakitScreenBackground.ignoresSafeArea())
            .navigationTitle("Transcription")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") {
                        dismiss()
                    }
                    .fontWeight(.semibold)
                }
            }
            .task {
                await loadVoicesFromBackend()
            }
            .sheet(item: $shareItem) { item in
                ShareActivityView(activityItems: [item.content])
            }
        }
    }
    
    // MARK: - Voice Filtering
    private var filteredVoices: [Voice] {
        let targetCode = selectedTargetLanguage.code.lowercased()
        let targetName = selectedTargetLanguage.name.lowercased()
        
        return voices.filter { voice in
            // Match gender
            if selectedGender != "ALL" && voice.gender.uppercased() != selectedGender {
                return false
            }
            
            // Match target language
            let vCode = voice.languageCode.lowercased()
            let vName = voice.languageName.lowercased()
            
            let matchesLang = vCode.contains(targetCode) ||
                              targetCode.contains(vCode) ||
                              vName.contains(targetName) ||
                              targetName.contains(vName)
            
            return matchesLang
        }
    }
    
    private func updateSelectedVoiceForLanguage(_ lang: TranslationLanguage) {
        if let match = filteredVoices.first {
            selectedVoice = match
        } else if let fallback = voices.first(where: { $0.languageCode.lowercased().contains(lang.code.lowercased()) }) {
            selectedVoice = fallback
        }
    }
    
    private func ensureValidSelectedVoice() {
        if !filteredVoices.isEmpty && !filteredVoices.contains(where: { $0.id == selectedVoice.id }) {
            if let first = filteredVoices.first {
                selectedVoice = first
            }
        }
    }
    
    // MARK: - Network Actions
    private func loadVoicesFromBackend() async {
        do {
            let fetchedVoices: [Voice] = try await HTTPClient.shared.request(.voices)
            if !fetchedVoices.isEmpty {
                await MainActor.run {
                    self.voices = fetchedVoices
                    updateSelectedVoiceForLanguage(selectedTargetLanguage)
                }
            }
        } catch {
            print("Failed to fetch voices for translation: \(error)")
        }
    }
    
    private func performTranslation() {
        isTranslating = true
        translationError = nil
        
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
                
                let source = LanguageHelper.languageCode(for: result.language)
                let req = TranslationRequest(
                    text: result.text,
                    sourceLanguage: source,
                    targetLanguage: selectedTargetLanguage.code
                )
                let reqBody = try JSONEncoder().encode(req)
                let resp: TranslationResponse = try await HTTPClient.shared.request(.translate, method: "POST", body: reqBody)
                
                await MainActor.run {
                    self.isTranslating = false
                    self.result.translatedText = resp.translatedText
                    self.translationError = nil
                }
            } catch {
                await MainActor.run {
                    self.isTranslating = false
                    self.translationError = error.userFriendlyMessage
                }
            }
        }
    }
    
    private func speakTranslatedText(_ text: String) {
        synthesisError = nil
        isSynthesizingTranslation = true
        synthesizeAndPlay(text: text, voice: selectedVoice) {
            self.isSynthesizingTranslation = false
        }
    }
    
    private func speakOriginalTranscript() {
        synthesisError = nil
        isSynthesizingOriginal = true
        // Pick an original voice matching result language
        let origVoice = voices.first(where: { v in
            v.languageName.localizedCaseInsensitiveContains(result.displayLanguage) ||
            result.displayLanguage.localizedCaseInsensitiveContains(v.languageName)
        }) ?? selectedVoice
        
        synthesizeAndPlay(text: result.text, voice: origVoice) {
            self.isSynthesizingOriginal = false
        }
    }
    
    private func synthesizeAndPlay(text: String, voice: Voice, completion: @escaping () -> Void) {
        Task {
            do {
                struct SynthesizeRequest: Codable {
                    let text: String
                    let voiceId: String
                    let voiceName: String
                    let voiceType: String
                    let outputFormat: String
                    let isElevenLabs: Bool
                    let isSarvam: Bool
                    let languageCode: String?
                }
                
                let isElevenLabs = voice.engine.lowercased() == "elevenlabs"
                let isSarvam = voice.engine.lowercased() == "sarvam"
                let voiceType = isElevenLabs ? "NATURAL" : (voice.isNeural ? "NEURAL" : "STANDARD")
                
                let req = SynthesizeRequest(
                    text: text,
                    voiceId: voice.id,
                    voiceName: voice.name,
                    voiceType: voiceType,
                    outputFormat: "mp3",
                    isElevenLabs: isElevenLabs,
                    isSarvam: isSarvam,
                    languageCode: voice.languageCode
                )
                
                let reqBody = try JSONEncoder().encode(req)
                let audioData = try await HTTPClient.shared.downloadBinary(.synthesize, body: reqBody)
                
                let tempDir = FileManager.default.temporaryDirectory
                let timestamp = Int64(Date().timeIntervalSince1970 * 1000)
                let audioURL = tempDir.appendingPathComponent("speakit_tts_\(timestamp).mp3")
                try audioData.write(to: audioURL, options: .atomic)
                
                await MainActor.run {
                    completion()
                    self.playerManager.loadAndPlay(
                        url: audioURL,
                        title: String(text.prefix(32)),
                        subtitle: "\(voice.name) (\(voice.engineDisplayName))"
                    )
                }
            } catch {
                await MainActor.run {
                    completion()
                    self.synthesisError = error.userFriendlyMessage
                    HapticManager.shared.error()
                }
            }
        }
    }

    private func exportTranscript(format: String) {
        HapticManager.shared.light()
        let fmt = format.uppercased()
        let text = result.text
        let language = result.displayLanguage
        let duration = result.formattedDuration
        let totalSecs = max(1, result.durationSeconds)
        let hours = totalSecs / 3600
        let mins = (totalSecs % 3600) / 60
        let secs = totalSecs % 60
        let srtEnd = String(format: "%02d:%02d:%02d,000", hours, mins, secs)
        let vttEnd = String(format: "%02d:%02d:%02d.000", hours, mins, secs)
        
        let formatted: String
        switch fmt {
        case "SRT":
            formatted = "1\n00:00:00,000 --> \(srtEnd)\n\(text)\n"
        case "VTT":
            formatted = "WEBVTT\n\n1\n00:00:00.000 --> \(vttEnd)\n\(text)\n"
        case "MARKDOWN", "MD":
            formatted = "# SpeakIT Transcription\n\n- **Language:** \(language)\n- **Duration:** \(duration)\n\n---\n\n\(text)\n"
        default:
            formatted = text
        }
        
        self.shareItem = ShareExportItem(content: formatted)
    }
}

#Preview {
    TranscriptionResultSheet(result: TranscriptionResult.sample)
}
