//
//  SpeakITHistoryRow.swift
//  SpeakIT
//
//  History item row matching 06_Activity.svg.
//

import SwiftUI

struct SpeakITHistoryRow: View {
    let item: HistoryItem
    var isPlaying: Bool = false
    var isLoading: Bool = false
    var isSelectionMode: Bool = false
    var isSelected: Bool = false
    var onSelect: (() -> Void)? = nil
    var onTap: (() -> Void)? = nil
    var onPlay: () -> Void
    
    var body: some View {
        HStack(spacing: 10) {
            if isSelectionMode {
                // Multiselect Checkbox
                Button(action: {
                    HapticManager.shared.selection()
                    onSelect?()
                }) {
                    Image(systemName: isSelected ? "checkmark.circle.fill" : "circle")
                        .font(.speakitTitleSection)
                        .foregroundColor(isSelected ? Color.speakitAccentText : Color.speakitTextTertiary)
                        .frame(width: SpeakITSpacing.minTouchTarget, height: SpeakITSpacing.minTouchTarget)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(isSelected ? "Deselect \(item.textSnippet)" : "Select \(item.textSnippet)")
            } else if item.engineType == "STT" && item.audioUrl == nil {
                // Microphone icon for STT items without audio URL
                Button(action: {
                    HapticManager.shared.light()
                    onTap?()
                }) {
                    ZStack {
                        Circle()
                            .fill(Color.speakitBadgeBackground)
                            .frame(width: 36, height: 36)
                        
                        Image(systemName: "mic.fill")
                            .font(.speakitCaption.weight(.bold))
                            .foregroundColor(Color.speakitAccentText)
                    }
                    .frame(width: SpeakITSpacing.minTouchTarget, height: SpeakITSpacing.minTouchTarget)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel("View transcription for \(item.textSnippet)")
            } else {
                // Play / Pause Button with On-Demand Loading State
                Button(action: {
                    HapticManager.shared.light()
                    onPlay()
                }) {
                    ZStack {
                        Circle()
                            .fill(isPlaying ? Color.speakitPrimary.opacity(0.15) : Color.speakitBadgeBackground)
                            .frame(width: 36, height: 36)
                        
                        if isLoading {
                            ProgressView()
                                .progressViewStyle(CircularProgressViewStyle(tint: Color.speakitPrimary))
                                .scaleEffect(0.75)
                        } else if isPlaying {
                            Image(systemName: "pause.fill")
                                .font(.speakitCaptionSmall.weight(.bold))
                                .foregroundColor(Color.speakitAccentText)
                        } else {
                            Image(systemName: "play.fill")
                                .font(.speakitCaptionSmall.weight(.bold))
                                .foregroundColor(Color.speakitAccentText)
                                .offset(x: 1)
                        }
                    }
                    .frame(width: SpeakITSpacing.minTouchTarget, height: SpeakITSpacing.minTouchTarget)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(isPlaying ? "Pause \(item.textSnippet)" : "Play \(item.textSnippet)")
            }
            
            // Row content button - tapping opens detail or toggles selection
            Button(action: {
                if isSelectionMode {
                    HapticManager.shared.selection()
                    onSelect?()
                } else {
                    onTap?()
                }
            }) {
                HStack(spacing: 8) {
                    VStack(alignment: .leading, spacing: 3) {
                        Text(item.textSnippet)
                            .font(.speakitSecondary.weight(.semibold))
                            .foregroundColor(Color.speakitTextPrimary)
                            .lineLimit(1)
                        
                        Text(item.subtitle)
                            .font(.speakitCaptionSmall)
                            .foregroundColor(Color.speakitTextSecondary)
                    }
                    
                    Spacer()
                    
                    HStack(spacing: 6) {
                        VStack(alignment: .trailing, spacing: 2) {
                            Text(item.formattedDate)
                                .font(.speakitCaptionSmall.weight(.semibold))
                                .foregroundColor(Color.speakitTextSecondary)
                            
                            Text(item.formattedTime)
                                .font(.speakitCaptionSmall)
                                .foregroundColor(Color.speakitTextTertiary)
                        }
                        
                        if !isSelectionMode {
                            Image(systemName: "chevron.right")
                                .font(.speakitCaptionSmall.weight(.semibold))
                                .foregroundColor(Color.speakitTextTertiary)
                        }
                    }
                }
                .frame(minHeight: SpeakITSpacing.minTouchTarget)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityAddTraits(isSelected ? .isSelected : [])
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
        .frame(minHeight: 70)
        .background(isSelected ? Color.speakitBadgeBackground.opacity(0.7) : Color.speakitCardSurface)
        .cornerRadius(14)
        .overlay(
            RoundedRectangle(cornerRadius: 14)
                .stroke(isSelected ? Color.speakitPrimary : Color.speakitBorder, lineWidth: isSelected ? 1.5 : 1)
        )
    }
}
