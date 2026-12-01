import SwiftUI

// MARK: - SpeakIT Dropdown Option Row
/// Reusable row component for dropdown menus that strictly enforces placing the
/// selection checkmark (tick icon) on the far RIGHT edge with title/icon on the left.
struct SpeakITDropdownOptionRow: View {
    let title: String
    var subtitle: String? = nil
    var icon: String? = nil
    let isSelected: Bool
    var accentColor: Color = Color.speakitPrimary
    let action: () -> Void

    var body: some View {
        Button(action: {
            HapticManager.shared.selection()
            action()
        }) {
            HStack(spacing: 10) {
                if let icon = icon {
                    Image(systemName: icon)
                        .font(.speakitSecondary.weight(.semibold))
                        .foregroundColor(isSelected ? Color.speakitAccentText : Color.speakitTextSecondary)
                        .frame(width: 18)
                        .accessibilityHidden(true)
                }
                
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.speakitSecondary.weight(isSelected ? .bold : .medium))
                        .foregroundColor(isSelected ? Color.speakitAccentText : Color.speakitTextPrimary)
                    
                    if let subtitle = subtitle {
                        Text(subtitle)
                            .font(.speakitCaptionSmall)
                            .foregroundColor(Color.speakitTextTertiary)
                    }
                }
                
                Spacer(minLength: 16)
                
                // Tick icon placed strictly on the far RIGHT
                if isSelected {
                    Image(systemName: "checkmark")
                        .font(.speakitCaption.weight(.bold))
                        .foregroundColor(Color.speakitAccentText)
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 10)
            .frame(minHeight: SpeakITSpacing.minTouchTarget)
            .background(isSelected ? accentColor.opacity(0.08) : Color.clear)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

// MARK: - SpeakIT Dropdown Container
/// An anchored popover container that encapsulates dropdown presentation state
/// and ensures native popover presentation across all iOS devices.
struct SpeakITDropdownContainer<Label: View, Content: View>: View {
    let label: () -> Label
    let content: (Binding<Bool>) -> Content

    @State private var isPresented: Bool = false

    init(
        @ViewBuilder label: @escaping () -> Label,
        @ViewBuilder content: @escaping (Binding<Bool>) -> Content
    ) {
        self.label = label
        self.content = content
    }

    var body: some View {
        Button(action: {
            HapticManager.shared.selection()
            isPresented.toggle()
        }) {
            label()
        }
        .buttonStyle(.plain)
        .popover(isPresented: $isPresented, attachmentAnchor: .point(.bottom), arrowEdge: .top) {
            content($isPresented)
                .presentationCompactAdaptation(.popover)
        }
    }
}

// MARK: - SpeakIT Dropdown Menu
/// Generic dropdown menu for a typed list of options. Renders all options with
/// checkmarks on the RIGHT side.
struct SpeakITDropdownMenu<T: Hashable, Label: View>: View {
    @Binding var selection: T
    let options: [T]
    let title: (T) -> String
    var subtitle: ((T) -> String?)? = nil
    var icon: ((T) -> String?)? = nil
    var accentColor: Color = Color.speakitPrimary
    var minWidth: CGFloat = 160
    var onSelected: ((T) -> Void)? = nil
    let label: () -> Label

    init(
        selection: Binding<T>,
        options: [T],
        title: @escaping (T) -> String,
        subtitle: ((T) -> String?)? = nil,
        icon: ((T) -> String?)? = nil,
        accentColor: Color = Color.speakitPrimary,
        minWidth: CGFloat = 160,
        onSelected: ((T) -> Void)? = nil,
        @ViewBuilder label: @escaping () -> Label
    ) {
        self._selection = selection
        self.options = options
        self.title = title
        self.subtitle = subtitle
        self.icon = icon
        self.accentColor = accentColor
        self.minWidth = minWidth
        self.onSelected = onSelected
        self.label = label
    }

    var body: some View {
        SpeakITDropdownContainer {
            label()
        } content: { isPresented in
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 0) {
                    ForEach(options, id: \.self) { option in
                        let isSelected = (selection == option)
                        SpeakITDropdownOptionRow(
                            title: title(option),
                            subtitle: subtitle?(option),
                            icon: icon?(option),
                            isSelected: isSelected,
                            accentColor: accentColor
                        ) {
                            selection = option
                            onSelected?(option)
                            isPresented.wrappedValue = false
                        }

                        if option != options.last {
                            Divider()
                                .padding(.horizontal, 10)
                                .opacity(0.4)
                        }
                    }
                }
                .padding(.vertical, 4)
            }
            .frame(minWidth: minWidth)
            .frame(maxHeight: min(CGFloat(options.count * 44 + 10), 320))
            .background(Color.speakitCardSurface)
        }
    }
}
