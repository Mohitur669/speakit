//
//  SpeakITTextField.swift
//  SpeakIT
//
//  Standard form text field matching 01_Login.svg.
//

import SwiftUI

struct SpeakITTextField: View {
    let placeholder: String
    @Binding var text: String
    var icon: String? = nil
    var isSecure: Bool = false
    var keyboardType: UIKeyboardType = .default
    var autoCapitalization: TextInputAutocapitalization = .never
    var textContentType: UITextContentType? = nil
    
    @State private var isPasswordVisible: Bool = false
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    
    var body: some View {
        HStack(spacing: 12) {
            if let icon = icon, !dynamicTypeSize.isAccessibilitySize {
                Image(systemName: icon)
                    .font(.speakitBody)
                    .foregroundColor(Color.speakitTextTertiary)
                    .accessibilityHidden(true)
            }
            
            if isSecure && !isPasswordVisible {
                SecureField(placeholder, text: $text)
                    .font(.speakitBody)
                    .foregroundColor(Color.speakitTextPrimary)
                    .textInputAutocapitalization(autoCapitalization)
                    .keyboardType(keyboardType)
                    .textContentType(textContentType)
                    .autocorrectionDisabled(true)
            } else {
                TextField(placeholder, text: $text)
                    .font(.speakitBody)
                    .foregroundColor(Color.speakitTextPrimary)
                    .textInputAutocapitalization(autoCapitalization)
                    .keyboardType(keyboardType)
                    .textContentType(textContentType)
                    .autocorrectionDisabled(true)
            }
            
            if isSecure {
                Button(action: {
                    isPasswordVisible.toggle()
                }) {
                    Image(systemName: isPasswordVisible ? "eye.slash.fill" : "eye.fill")
                        .font(.speakitBody)
                        .foregroundColor(Color.speakitTextTertiary)
                        .frame(minWidth: SpeakITSpacing.minTouchTarget, minHeight: SpeakITSpacing.minTouchTarget)
                        .contentShape(Rectangle())
                }
                .accessibilityLabel(isPasswordVisible ? "Hide password" : "Show password")
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 4)
        .frame(minHeight: SpeakITSpacing.inputHeight)
        .background(Color.speakitCardSurface)
        .cornerRadius(SpeakITSpacing.inputRadius)
        .overlay(
            RoundedRectangle(cornerRadius: SpeakITSpacing.inputRadius)
                .stroke(Color.speakitBorder, lineWidth: 1)
        )
    }
}
