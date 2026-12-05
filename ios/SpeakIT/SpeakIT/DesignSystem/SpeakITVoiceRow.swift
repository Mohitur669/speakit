//
//  SpeakITVoiceRow.swift
//  SpeakIT
//
//  Voice row item matching 03_Voice_Catalog.svg.
//

import SwiftUI

struct SpeakITVoiceRow: View {
    let voice: Voice
    let isSelected: Bool
    let isLocked: Bool
    var onSelect: () -> Void
    var onPreview: (() -> Void)? = nil
    
    private var hasPreview: Bool {
        guard let raw = voice.previewURL?.trimmingCharacters(in: .whitespacesAndNewlines) else { return false }
        return !raw.isEmpty && URL(string: raw) != nil
    }
    
    var body: some View {
        HStack(spacing: 8) {
            if let onPreview = onPreview, hasPreview {
                Button(action: {
                    HapticManager.shared.light()
                    onPreview()
                }) {
                    ZStack {
                        Circle()
                            .fill(Color.speakitBadgeBackground)
                            .frame(width: 34, height: 34)
                        
                        Image(systemName: "play.fill")
                            .font(.speakitCaptionSmall.weight(.bold))
                            .foregroundColor(Color.speakitAccentText)
                            .offset(x: 1)
                    }
                    .frame(width: SpeakITSpacing.minTouchTarget, height: SpeakITSpacing.minTouchTarget)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Preview \(voice.name)")
            }
            
            // Select Voice Row Button
            Button(action: {
                HapticManager.shared.selection()
                onSelect()
            }) {
                HStack(spacing: 8) {
                    VStack(alignment: .leading, spacing: 2) {
                        HStack(spacing: 6) {
                            Text(voice.name)
                                .font(.speakitHeadline)
                                .foregroundColor(Color.speakitTextPrimary)
                                .lineLimit(1)
                            
                            if !voice.gender.isEmpty {
                                Text(voice.gender.capitalized)
                                    .font(.speakitCaptionSmall.weight(.medium))
                                    .foregroundColor(Color.speakitTextTertiary)
                            }
                            
                            if isLocked {
                                Image(systemName: "lock.fill")
                                    .font(.speakitCaptionSmall)
                                    .foregroundColor(Color.speakitTextTertiary)
                                    .accessibilityLabel("\(voice.requiresPlan.displayName) required")
                            }
                        }
                        
                        Text(voice.subtitle)
                            .font(.speakitCaption)
                            .foregroundColor(Color.speakitTextSecondary)
                            .lineLimit(2)
                    }
                    
                    Spacer()
                }
                .frame(minHeight: SpeakITSpacing.minTouchTarget)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel("\(voice.name), \(voice.gender.capitalized), \(voice.subtitle)\(isLocked ? ", requires \(voice.requiresPlan.displayName)" : "")")
            .accessibilityAddTraits(isSelected ? .isSelected : [])
            
            if isSelected {
                Image(systemName: "checkmark.circle.fill")
                    .font(.speakitHeadline)
                    .foregroundColor(Color.speakitAccentText)
                    .accessibilityHidden(true)
            }
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 8)
        .frame(minHeight: 60)
        .background(isSelected ? Color.speakitBadgeBackground.opacity(0.7) : Color.speakitCardSurface)
        .cornerRadius(14)
        .overlay(
            RoundedRectangle(cornerRadius: 14)
                .stroke(isSelected ? Color.speakitPrimary : Color.speakitBorder, lineWidth: isSelected ? 1.5 : 1)
        )
    }
}
