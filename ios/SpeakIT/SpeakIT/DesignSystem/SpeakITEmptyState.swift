//
//  SpeakITEmptyState.swift
//  SpeakIT
//
//  Empty state component for empty lists and initial states.
//

import SwiftUI

struct SpeakITEmptyState: View {
    let icon: String
    let title: String
    let description: String
    var buttonTitle: String? = nil
    var action: (() -> Void)? = nil
    
    var body: some View {
        VStack(spacing: 16) {
            ZStack {
                Circle()
                    .fill(Color.speakitBadgeBackground)
                    .frame(width: 64, height: 64)
                
                Image(systemName: icon)
                    .font(.speakitTitleLarge)
                    .foregroundColor(Color.speakitAccentText)
            }
            .accessibilityHidden(true)
            
            Text(title)
                .font(.speakitHeadline)
                .foregroundColor(Color.speakitTextPrimary)
                .multilineTextAlignment(.center)
            
            Text(description)
                .font(.speakitSecondary)
                .foregroundColor(Color.speakitTextSecondary)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 32)
            
            if let buttonTitle = buttonTitle, let action = action {
                Button(action: action) {
                    Text(buttonTitle)
                        .font(.speakitSecondary.weight(.semibold))
                        .foregroundColor(Color.speakitAccentText)
                        .padding(.horizontal, 16)
                        .frame(minHeight: SpeakITSpacing.minTouchTarget)
                        .background(Color.speakitBadgeBackground)
                        .clipShape(Capsule())
                }
                .padding(.top, 8)
            }
        }
        .padding(.vertical, 32)
        .frame(maxWidth: .infinity)
    }
}
