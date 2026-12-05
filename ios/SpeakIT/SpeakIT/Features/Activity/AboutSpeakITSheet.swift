//
//  AboutSpeakITSheet.swift
//  SpeakIT
//
//  Native in-app About view matching frontend about.component.ts.
//

import SwiftUI

struct AboutSpeakITSheet: View {
    @Environment(\.dismiss) private var dismiss
    
    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 24) {
                    // Hero Section
                    VStack(spacing: 10) {
                        Image(systemName: "waveform.circle.fill")
                            .font(.largeTitle)
                            .imageScale(.large)
                            .foregroundColor(Color.speakitAccentText)
                            .padding(.top, 8)
                        
                        Text("SpeakIT")
                            .font(.speakitTitleLarge)
                            .foregroundColor(Color.speakitTextPrimary)
                        
                        Text("Giving voice to the internet")
                            .font(.speakitHeadline)
                            .foregroundColor(Color.speakitAccentText)
                        
                        Text("We build the infrastructure for the next generation of auditory and voice synthesis experiences.")
                            .font(.speakitSecondary)
                            .foregroundColor(Color.speakitTextSecondary)
                            .multilineTextAlignment(.center)
                            .padding(.horizontal, 16)
                    }
                    
                    // Mission Card
                    VStack(alignment: .leading, spacing: 10) {
                        HStack(spacing: 8) {
                            Text("OUR MISSION")
                                .font(.speakitCaptionSmall.weight(.bold))
                                .foregroundColor(Color.speakitAccentText)
                                .padding(.horizontal, 8)
                                .padding(.vertical, 3)
                                .background(Color.speakitBadgeBackground)
                                .clipShape(Capsule())
                        }
                        
                        Text("Democratizing studio-quality speech")
                            .font(.speakitTitleSection.weight(.bold))
                            .foregroundColor(Color.speakitTextPrimary)
                        
                        Text("Historically, high-quality voiceovers required expensive studio rentals, professional voice actors, and hours of post-production. SpeakIT transforms text into natural, emotional, and highly expressive speech in milliseconds using state-of-the-art neural networks.")
                            .font(.speakitSecondary)
                            .foregroundColor(Color.speakitTextSecondary)
                            .lineSpacing(4)
                    }
                    .padding(18)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color.speakitCardSurface)
                    .cornerRadius(18)
                    .overlay(
                        RoundedRectangle(cornerRadius: 18)
                            .stroke(Color.speakitBorder, lineWidth: 1)
                    )
                    
                    // Core Values
                    VStack(alignment: .leading, spacing: 14) {
                        Text("CORE VALUES")
                            .font(.speakitCaptionSmall.weight(.bold))
                            .foregroundColor(Color.speakitTextTertiary)
                        
                        valueRow(
                            icon: "bolt.fill",
                            title: "Speed Matters",
                            description: "Sub-second synthesis delivery with optimized audio pipelines and caching."
                        )
                        
                        Divider()
                        
                        valueRow(
                            icon: "lock.shield.fill",
                            title: "Privacy First",
                            description: "Your intellectual property is strictly protected and never used to train global AI models."
                        )
                        
                        Divider()
                        
                        valueRow(
                            icon: "globe",
                            title: "Multilingual Inclusivity",
                            description: "World-class Indian language neural voices (Sarvam) alongside international accents (ElevenLabs & AWS Polly)."
                        )
                    }
                    .padding(18)
                    .background(Color.speakitCardSurface)
                    .cornerRadius(18)
                    .overlay(
                        RoundedRectangle(cornerRadius: 18)
                            .stroke(Color.speakitBorder, lineWidth: 1)
                    )
                    
                    // App Version Footer
                    VStack(spacing: 4) {
                        Text("SpeakIT iOS • Version 1.0.0 (Build 27)")
                            .font(.speakitCaption.weight(.medium))
                            .foregroundColor(Color.speakitTextTertiary)
                        Text("Engineered by Mohd Mohitur Rahaman")
                            .font(.speakitCaptionSmall)
                            .foregroundColor(Color.speakitTextTertiary)
                    }
                    .padding(.bottom, 16)
                }
                .padding(.horizontal, SpeakITSpacing.screenMargin)
                .padding(.bottom, 24)
            }
            .background(Color.speakitScreenBackground.ignoresSafeArea())
            .navigationTitle("About SpeakIT")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") {
                        dismiss()
                    }
                    .font(.speakitHeadline)
                    .foregroundColor(Color.speakitAccentText)
                }
            }
        }
    }
    
    private func valueRow(icon: String, title: String, description: String) -> some View {
        HStack(alignment: .top, spacing: 14) {
            ZStack {
                Circle()
                    .fill(Color.speakitBadgeBackground)
                    .frame(width: 36, height: 36)
                
                Image(systemName: icon)
                    .font(.speakitSecondary.weight(.semibold))
                    .foregroundColor(Color.speakitAccentText)
            }
            
            VStack(alignment: .leading, spacing: 3) {
                Text(title)
                    .font(.speakitSecondary.weight(.bold))
                    .foregroundColor(Color.speakitTextPrimary)
                
                Text(description)
                    .font(.speakitCaption)
                    .foregroundColor(Color.speakitTextSecondary)
                    .lineSpacing(2)
            }
        }
    }
}

#Preview {
    AboutSpeakITSheet()
}
