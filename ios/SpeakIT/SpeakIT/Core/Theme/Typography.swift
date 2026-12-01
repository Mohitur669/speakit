//
//  Typography.swift
//  SpeakIT
//
//  Design System Typography scale supporting Dynamic Type.
//

import SwiftUI

extension Font {
    // Large Title (Dynamic Type)
    static var speakitTitleLarge: Font {
        .system(.largeTitle, design: .default, weight: .bold)
    }

    // Section Title (Dynamic Type)
    static var speakitTitleSection: Font {
        .system(.title2, design: .default, weight: .bold)
    }

    // Headline (Dynamic Type)
    static var speakitHeadline: Font {
        .system(.headline, design: .default, weight: .semibold)
    }

    // Body (Dynamic Type)
    static var speakitBody: Font {
        .system(.body, design: .default, weight: .regular)
    }

    // Secondary / Subheadline (Dynamic Type)
    static var speakitSecondary: Font {
        .system(.subheadline, design: .default, weight: .regular)
    }

    // Caption (Dynamic Type)
    static var speakitCaption: Font {
        .system(.caption, design: .default, weight: .medium)
    }

    // Small Caption (Dynamic Type)
    static var speakitCaptionSmall: Font {
        .system(.caption2, design: .default, weight: .regular)
    }

    // Monospaced badge / timer (Dynamic Type)
    static var speakitMonoBadge: Font {
        .system(.footnote, design: .rounded, weight: .semibold).monospacedDigit()
    }

    // Prominent timer (Dynamic Type)
    static var speakitTimer: Font {
        .system(.largeTitle, design: .rounded, weight: .bold).monospacedDigit()
    }
}
