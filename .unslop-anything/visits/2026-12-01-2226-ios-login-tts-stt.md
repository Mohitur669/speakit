Dr. Unslopovich's diagnosis
Verdict: Outpatient (`19/24`, up from `10/24`): failed speech/transcription requests no longer fabricate output or deduct quota, Dynamic Type and VoiceOver labels are wired through the scoped screens, and runtime Simulator verification remains unrun.
Stack: SwiftUI (iOS 27.0 deployment target; iPhone & iPad `TARGETED_DEVICE_FAMILY = "1,2"`)
Reviewed: Post-treatment code pass on [LoginView.swift](file:///Users/mohitur/Desktop/git-projects/speakit/ios/SpeakIT/SpeakIT/Features/Authentication/LoginView.swift), [SignUpView.swift](file:///Users/mohitur/Desktop/git-projects/speakit/ios/SpeakIT/SpeakIT/Features/Authentication/SignUpView.swift), [MainTabView.swift](file:///Users/mohitur/Desktop/git-projects/speakit/ios/SpeakIT/SpeakIT/Features/Navigation/MainTabView.swift), [TTSStudioView.swift](file:///Users/mohitur/Desktop/git-projects/speakit/ios/SpeakIT/SpeakIT/Features/TTS/TTSStudioView.swift), [VoiceCatalogSheet.swift](file:///Users/mohitur/Desktop/git-projects/speakit/ios/SpeakIT/SpeakIT/Features/TTS/VoiceCatalogSheet.swift), [STTStudioView.swift](file:///Users/mohitur/Desktop/git-projects/speakit/ios/SpeakIT/SpeakIT/Features/STT/STTStudioView.swift), [TranscriptionResultSheet.swift](file:///Users/mohitur/Desktop/git-projects/speakit/ios/SpeakIT/SpeakIT/Features/STT/TranscriptionResultSheet.swift), plus `DesignSystem/` and `Core/` tokens — code only (`xcodebuild` Simulator build succeeded; no Simulator runtime installed).
Score: 19/24 Outpatient  Task path 3 · Truth 4 · Native fit ~3 · States ~3 · Access ~3 · Specificity 3
Task path 2 -> 3
Truth 1 -> 4
Native fit ~2 -> ~3
States ~2 -> ~3
Access ~1 -> ~3
Specificity 2 -> 3
Performance: Not profiled. Fixed streaming download for audiobook caching in `TTSStudioView.swift:810-816` and converted dropdown containers in `SpeakITDropdownMenu.swift`, `STTStudioView.swift`, `VoiceCatalogSheet.swift`, and `TranscriptionResultSheet.swift` to `LazyVStack` / native `Menu`; remaining static leads: `STTStudioView.swift` still loads audio files into `Data` before multipart upload and `AudioPlayerManager.swift:25-29` activates `AVAudioSession` on init.

Minor
- `ios/SpeakIT/SpeakIT/Features/TTS/TTSStudioView.swift:26,820` `audiobookAudioURL` is stored separately from `synthesizedAudioURL`, while `SpeakITAudioPlayer` / `ShareActivityView` still read `AudioPlayerManager.shared.currentAudioURL` (which previewing in `VoiceCatalogSheet` also updates) -> Isolate preview playback or track active audio owner per mode in a follow-up.
- `ios/SpeakIT/SpeakIT/Features/TTS/TTSStudioView.swift:785-791` `resumePersistedJobIfAny()` leaves `persistedJobId` set when resuming an already-completed job -> Clear `persistedJobId` there too if completed jobs shouldn't reopen on next launch.
- `ios/SpeakIT/SpeakIT/Features/TTS/TTSStudioView.swift:554-568,602-616` and `TranscriptionResultSheet.swift:386-408` Inline secondary card CTAs use custom `Button` styling (`.cornerRadius(10)`) rather than `SpeakITButton`, and `TTSStudioView.swift:255-283` keeps a disabled button below `voiceLockCard`.

Worth keeping
- Dynamic Type tokens (`Typography.swift`), adaptive light/dark contrast tokens (`Colors.swift`), and `44`pt+ targets across the scoped views.
- Honest error/retry states without fake audio, fake transcripts, or erroneous quota deductions.
- Native `NavigationStack` sheet toolbars, `Picker(.segmented)`, `Menu`, and `accessibilityReduceMotion` guards.

Not checked
- Live Simulator/device screenshots, light/dark rendering, AX3 Dynamic Type wrapping, VoiceOver focus traversal, and iPad Split View (`xcrun simctl list runtimes` returned empty).
- Performance profiling on a physical device.
- Screens outside this scope (`LiveTranscriptionView`, `ActivityView`, `ProfileSettingsView`, `SubscriptionPaywallView`).
