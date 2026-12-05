//
//  SpeakITButton.swift
//  SpeakIT
//
//  Reusable primary and secondary buttons matching the design system.
//

import SwiftUI

enum SpeakITButtonStyle {
    case primary
    case secondary
    case outline
    case destructive
}

struct SpeakITButton: View {
    let title: String
    var icon: String? = nil
    var style: SpeakITButtonStyle = .primary
    var isLoading: Bool = false
    var isEnabled: Bool = true
    let action: () -> Void
    
    var body: some View {
        Button(action: {
            guard isEnabled && !isLoading else { return }
            HapticManager.shared.medium()
            action()
        }) {
            HStack(spacing: 8) {
                if isLoading {
                    ProgressView()
                        .progressViewStyle(CircularProgressViewStyle(tint: textColor))
                        .scaleEffect(0.9)
                } else {
                    if let icon = icon {
                        Image(systemName: icon)
                            .font(.speakitBody.weight(.semibold))
                    }
                    Text(title)
                        .font(.speakitHeadline.weight(.bold))
                }
            }
            .padding(.horizontal, SpeakITSpacing.card)
            .padding(.vertical, 8)
            .frame(maxWidth: .infinity, minHeight: SpeakITSpacing.buttonHeight)
            .background(effectiveBackgroundView)
            .foregroundColor(effectiveTextColor)
            .cornerRadius(SpeakITSpacing.buttonRadius)
            .overlay(
                RoundedRectangle(cornerRadius: SpeakITSpacing.buttonRadius)
                    .stroke(borderColor, lineWidth: (style == .outline || !isEnabled) ? 1 : 0)
            )
        }
        .disabled(!isEnabled || isLoading)
        .accessibilityLabel(title)
    }

    @ViewBuilder
    private var effectiveBackgroundView: some View {
        if !isEnabled {
            Color.speakitBadgeBackground
        } else {
            backgroundView
        }
    }

    private var effectiveTextColor: Color {
        if !isEnabled {
            return Color.speakitAccentText
        }
        return textColor
    }
    
    @ViewBuilder
    private var backgroundView: some View {
        switch style {
        case .primary:
            Color.speakitPrimary
        case .secondary:
            Color.speakitBadgeBackground
        case .outline:
            Color.clear
        case .destructive:
            Color.speakitDestructiveLight
        }
    }
    
    private var textColor: Color {
        switch style {
        case .primary:
            return .white
        case .secondary:
            return Color.speakitAccentText
        case .outline:
            return Color.speakitTextPrimary
        case .destructive:
            return Color.speakitDestructive
        }
    }
    
    private var borderColor: Color {
        if !isEnabled {
            return Color.speakitPrimary.opacity(0.28)
        }
        switch style {
        case .outline:
            return Color.speakitBorder
        default:
            return .clear
        }
    }
}
