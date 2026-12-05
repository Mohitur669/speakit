# Chart

Stack: SwiftUI (iOS 27.0) and Angular 21.2.20 / Tailwind CSS 4.3.0 (Web)
Platforms: iOS, iPad, web
Visits: on

## Top tasks
1. Generate speech from text or PDF documents (`TTSStudioView` on iOS; `/tts` on web)
2. Record, import, or live-stream audio for transcription and translation (`STTStudioView` / `LiveTranscriptionView` on iOS; `/stt` on web)
3. Review usage/activity history, manage account settings, and upgrade subscription plans (`ActivityView` / `ProfileSettingsView` / `SubscriptionPaywallView` on iOS; `/settings/*` on web)

## Users and context
Multilingual creators, developers, and everyday speakers using SpeakIT one-handed on iPhone/iPad for quick voice clips and live transcription, or at a desk on iPad/web for long-form synthesis, translation, and subtitle export.

## Brand
- Color: `#6366F1` (`speakitPrimary` on iOS; adaptive `#4F46E5`/`#A5B4FC` `speakitAccentText` on tinted surfaces), `#0EA5E9` (`speakitSecondary`) on iOS; zinc/neutral + `#3B82F6` on web
- Type: System SF Pro with Dynamic Type text styles and tabular monospaced figures on iOS; Inter / system sans-serif on web
- Keep: Solid `#6366F1` primary CTAs on iOS (`speakitPrimaryGradient` is retired); `"Speak"` / `"Text to Speech"` naming for Tab 0 / TTS studio (never `"Translate"`).
- Style: none

## Accepted
- `speakitPrimaryGradient` retired: Primary CTAs use solid `speakitPrimary` (`#6366F1`), no purple/indigo gradients (User decision, 2026-12-02)
- Tab 0 / TTS naming: Labeled `"Speak"` / `"Text to Speech"` rather than `"Translate"` (User decision, 2026-12-02)
- No dead-end OAuth buttons: Never render `"Continue with Google"` unless real `ASWebAuthenticationSession` / OAuth flow is wired (User decision, 2026-12-02)
- No silent fake fallbacks: Simulated audio/transcripts allowed only behind `-mockAuth` or explicit UI-test launch arguments, never on real network/API failures (User decision, 2026-12-02)
- Motion & accessibility floor: `accessibilityReduceMotion` (`prefers-reduced-motion` on web) must guard every repeating/looping animation; Dynamic Type text styles and `44x44`pt (`44px` web touch / `24px` pointer) minimum targets are required app-wide (User decision, 2026-12-02)

## Off limits
- Legal & company content parity rule: Do not alter legal/policy/company copy between `frontend/src/app/features/marketing/{legal,about,contact,blog}` and iOS `*Sheet.swift` without synchronizing both.
- Business logic, API contracts, and Sentry/analytics wiring remain unchanged.
