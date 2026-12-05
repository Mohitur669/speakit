//
//  LiveChatDetailView.swift
//  SpeakIT
//
//  Full-session dialogue viewer for Live Conversation history matching 10_Live_Chat_Detail.jpg.
//

import SwiftUI

struct LiveChatDetailView: View {
    let item: HistoryItem
    @Environment(\.dismiss) private var dismiss
    @State private var copiedToClipboard: Bool = false
    @State private var playingTurnId: UUID? = nil
    
    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                // Metadata Strip Pill
                HStack(spacing: 8) {
                    let turns = item.liveChatTurnCount
                    Text("\(turns) \(turns == 1 ? "Turn" : "Turns")")
                        .font(.speakitCaptionSmall.weight(.bold))
                    Text("•")
                        .font(.speakitCaptionSmall)
                    Text("\(item.characterCount.formatted()) characters")
                        .font(.speakitCaptionSmall.weight(.medium))
                    Text("•")
                        .font(.speakitCaptionSmall)
                    Text(item.timeAgoFormatted)
                        .font(.speakitCaptionSmall.weight(.medium))
                }
                .foregroundColor(Color.speakitTextSecondary)
                .padding(.horizontal, 14)
                .padding(.vertical, 6)
                .background(Color.speakitCardSurface)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(Color.speakitBorder, lineWidth: 1))
                .padding(.vertical, 8)
                
                // Conversation Dialogue Scroll
                ScrollView {
                    LazyVStack(spacing: 14) {
                        let turns = item.parsedLiveChatTurns
                        if turns.isEmpty {
                            VStack(alignment: .leading, spacing: 10) {
                                Text("Full Transcript")
                                    .font(.speakitCaption.weight(.bold))
                                    .foregroundColor(Color.speakitTextSecondary)
                                Text(item.displayText)
                                    .font(.speakitBody)
                                    .foregroundColor(Color.speakitTextPrimary)
                                    .lineSpacing(4)
                            }
                            .padding(16)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(Color.speakitCardSurface)
                            .cornerRadius(SpeakITSpacing.cardRadius)
                            .overlay(
                                RoundedRectangle(cornerRadius: SpeakITSpacing.cardRadius)
                                    .stroke(Color.speakitBorder, lineWidth: 1)
                            )
                            .padding(.top, 8)
                        } else {
                            ForEach(turns) { turn in
                                turnBubble(turn)
                            }
                        }
                    }
                    .padding(.horizontal, SpeakITSpacing.screenMargin)
                    .padding(.vertical, 12)
                }
                
                // Bottom Action Bar
                HStack(spacing: 12) {
                    Button(action: {
                        UIPasteboard.general.string = exportContent
                        HapticManager.shared.success()
                        withAnimation {
                            copiedToClipboard = true
                        }
                        DispatchQueue.main.asyncAfter(deadline: .now() + 2.0) {
                            copiedToClipboard = false
                        }
                    }) {
                        HStack(spacing: 6) {
                            Image(systemName: copiedToClipboard ? "checkmark" : "doc.on.doc")
                            Text(copiedToClipboard ? "Copied" : "Copy All")
                        }
                        .font(.speakitSecondary.weight(.semibold))
                        .frame(maxWidth: .infinity, minHeight: SpeakITSpacing.minTouchTarget)
                        .background(Color.speakitCardSurface)
                        .foregroundColor(Color.speakitTextPrimary)
                        .cornerRadius(12)
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.speakitBorder, lineWidth: 1))
                    }
                    
                    ShareLink(item: exportContent, subject: Text(item.liveChatTitle)) {
                        HStack(spacing: 6) {
                            Image(systemName: "square.and.arrow.up")
                            Text("Export Transcript")
                        }
                        .font(.speakitSecondary.weight(.semibold))
                        .frame(maxWidth: .infinity, minHeight: SpeakITSpacing.minTouchTarget)
                        .background(Color.speakitPrimary)
                        .foregroundColor(.white)
                        .cornerRadius(12)
                    }
                }
                .padding(.horizontal, SpeakITSpacing.screenMargin)
                .padding(.vertical, 12)
                .background(Color.speakitCardSurface)
                .overlay(
                    Rectangle()
                        .frame(height: 1)
                        .foregroundColor(Color.speakitBorder),
                    alignment: .top
                )
            }
            .background(Color.speakitScreenBackground.ignoresSafeArea())
            .navigationTitle(item.liveChatTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    ShareLink(item: exportContent, subject: Text(item.liveChatTitle)) {
                        Image(systemName: "square.and.arrow.up")
                            .foregroundColor(Color.speakitAccentText)
                    }
                    .accessibilityLabel("Share conversation")
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") {
                        dismiss()
                    }
                    .fontWeight(.semibold)
                }
            }
        }
    }
    
    private func turnBubble(_ turn: LiveChatTurn) -> some View {
        let isSpeakerA = turn.isSpeakerA
        let accentColor = isSpeakerA ? Color.speakitAccentText : Color.speakitSecondary
        let bubbleBg = isSpeakerA
            ? Color.speakitBadgeBackground
            : Color.speakitCard
        
        let tl: CGFloat = isSpeakerA ? 4 : 18
        let tr: CGFloat = isSpeakerA ? 18 : 4
        let bl: CGFloat = 18
        let br: CGFloat = 18
        
        return HStack(alignment: .bottom, spacing: 8) {
            if isSpeakerA {
                avatarCircle(initial: String(turn.speakerName.prefix(1)), color: accentColor, isSpeakerA: true)
            } else {
                Spacer(minLength: 40)
            }
            
            VStack(alignment: isSpeakerA ? .leading : .trailing, spacing: 6) {
                HStack(spacing: 6) {
                    if !isSpeakerA { Spacer() }
                    Text(turn.speakerName)
                        .font(.speakitCaptionSmall.weight(.bold))
                        .foregroundColor(accentColor)
                    Text("(\(turn.speakerLanguage))")
                        .font(.speakitCaptionSmall.weight(.semibold))
                        .foregroundColor(Color.speakitTextTertiary)
                }
                
                HStack(alignment: .top, spacing: 8) {
                    Text(turn.originalText)
                        .font(.speakitBody.weight(.medium))
                        .foregroundColor(Color.speakitTextPrimary)
                        .lineSpacing(3)
                        .textSelection(.enabled)
                    
                    Button(action: {
                        HapticManager.shared.light()
                        LocalSpeechSpeaker.shared.speak(text: turn.originalText, languageCode: turn.speakerLanguage)
                    }) {
                        Image(systemName: "speaker.wave.2")
                            .font(.speakitSecondary)
                            .foregroundColor(accentColor)
                            .frame(width: SpeakITSpacing.minTouchTarget, height: SpeakITSpacing.minTouchTarget)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Speak \(turn.speakerName) original text")
                }
                
                if let translated = turn.translatedText, !translated.isEmpty, translated != turn.originalText {
                    VStack(alignment: isSpeakerA ? .leading : .trailing, spacing: 2) {
                        Divider()
                            .background(isSpeakerA ? Color.speakitPrimary.opacity(0.15) : Color.speakitBorder)
                            .padding(.vertical, 2)
                        
                        HStack(alignment: .top, spacing: 6) {
                            Text(translated)
                                .font(.speakitSecondary)
                                .foregroundColor(Color.speakitTextSecondary)
                                .lineSpacing(3)
                                .textSelection(.enabled)
                            
                            Button(action: {
                                HapticManager.shared.light()
                                let targetCode = turn.targetLanguage ?? "en-US"
                                LocalSpeechSpeaker.shared.speak(text: translated, languageCode: targetCode)
                            }) {
                                Image(systemName: "speaker.wave.1")
                                    .font(.speakitCaption)
                                    .foregroundColor(accentColor)
                                    .frame(width: SpeakITSpacing.minTouchTarget, height: SpeakITSpacing.minTouchTarget)
                                    .contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Speak translation")
                        }
                    }
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 10)
            .background(bubbleBg)
            .clipShape(RoundedCornerShape(tl: tl, tr: tr, bl: bl, br: br))
            .overlay(
                RoundedCornerShape(tl: tl, tr: tr, bl: bl, br: br)
                    .stroke(isSpeakerA ? Color.speakitPrimary.opacity(0.25) : Color.speakitBorder, lineWidth: 1)
            )
            
            if !isSpeakerA {
                avatarCircle(initial: String(turn.speakerName.prefix(1)), color: accentColor, isSpeakerA: false)
            } else {
                Spacer(minLength: 40)
            }
        }
    }
    
    private func avatarCircle(initial: String, color: Color, isSpeakerA: Bool) -> some View {
        ZStack {
            Circle()
                .fill(isSpeakerA ? Color.speakitBadgeBackground : Color.speakitCard)
                .frame(width: 32, height: 32)
                .overlay(Circle().stroke(isSpeakerA ? color.opacity(0.3) : Color.speakitBorder, lineWidth: 1))
            Text(initial.uppercased())
                .font(.speakitCaption.weight(.bold))
                .foregroundColor(color)
        }
        .accessibilityHidden(true)
    }
    
    private var exportContent: String {
        var lines: [String] = ["=== \(item.liveChatTitle) ===", "Date: \(item.formattedDateAndTime)", ""]
        for turn in item.parsedLiveChatTurns {
            lines.append("[\(turn.speakerName)] (\(turn.speakerLanguage)): \(turn.originalText)")
            if let translated = turn.translatedText, !translated.isEmpty {
                lines.append("  ↳ [\(turn.targetLanguage ?? "")]: \(translated)")
            }
            lines.append("")
        }
        return lines.joined(separator: "\n")
    }
}
