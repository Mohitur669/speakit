//
//  VoiceCatalogSheet.swift
//  SpeakIT
//
//  Voice selection catalog modal matching 03_Voice_Catalog.svg
//  with high-contrast, fully adaptive language, gender, and engine filtering.
//  Pinned bottom action button and visible reset controls.
//

import SwiftUI

struct VoiceCatalogSheet: View {
    @Binding var selectedVoice: Voice
    @Environment(\.dismiss) private var dismiss
    @Environment(AppState.self) private var appState
    
    @State private var searchText: String = ""
    @State private var selectedCategory: VoiceCategory = .all
    @State private var selectedGender: String = "ALL" // "ALL", "FEMALE", "MALE"
    @State private var selectedLanguage: String = "ALL"
    @State private var voices: [Voice] = Voice.samples
    @State private var tempSelectedVoice: Voice
    @State private var voicesLoadError: String? = nil
    @State private var showPaywall: Bool = false
    
    init(selectedVoice: Binding<Voice>) {
        self._selectedVoice = selectedVoice
        self._tempSelectedVoice = State(initialValue: selectedVoice.wrappedValue)
    }
    
    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                // Search Bar
                HStack(spacing: 8) {
                    Image(systemName: "magnifyingglass")
                        .font(.speakitSecondary.weight(.medium))
                        .foregroundColor(Color.speakitTextTertiary)
                        .accessibilityHidden(true)
                    
                    TextField("Search by name, language or dialect…", text: $searchText)
                        .font(.speakitBody)
                        .foregroundColor(Color.speakitTextPrimary)
                    
                    if !searchText.isEmpty {
                        Button(action: { searchText = "" }) {
                            Image(systemName: "xmark.circle.fill")
                                .foregroundColor(Color.speakitTextTertiary)
                                .frame(minWidth: SpeakITSpacing.minTouchTarget, minHeight: SpeakITSpacing.minTouchTarget)
                                .contentShape(Rectangle())
                        }
                        .accessibilityLabel("Clear search")
                    }
                }
                .padding(.leading, 12)
                .padding(.trailing, searchText.isEmpty ? 12 : 2)
                .frame(minHeight: SpeakITSpacing.minTouchTarget)
                .background(Color.speakitCardSurface)
                .cornerRadius(12)
                .overlay(
                    RoundedRectangle(cornerRadius: 12)
                        .stroke(Color.speakitBorder, lineWidth: 1)
                )
                .padding(.horizontal, SpeakITSpacing.screenMargin)
                .padding(.top, 8)
                
                // Primary Engine Filter Chips Horizontal Bar
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(VoiceCategory.allCases) { category in
                            let isSelected = selectedCategory == category
                            Button(action: {
                                HapticManager.shared.selection()
                                withAnimation(.easeInOut(duration: 0.15)) {
                                    selectedCategory = category
                                    validateLanguageSelection()
                                }
                            }) {
                                Text(category.rawValue)
                                    .font(.speakitCaption.weight(isSelected ? .bold : .semibold))
                                    .foregroundColor(isSelected ? .white : Color.speakitTextPrimary)
                                    .padding(.horizontal, 16)
                                    .padding(.vertical, 8)
                                    .frame(minHeight: SpeakITSpacing.minTouchTarget)
                                    .background(isSelected ? Color.speakitPrimary : Color.speakitCardSurface)
                                    .clipShape(Capsule())
                                    .overlay(
                                        Capsule()
                                            .stroke(isSelected ? Color.speakitPrimary : Color.speakitBorder, lineWidth: 1)
                                    )
                            }
                            .accessibilityAddTraits(isSelected ? .isSelected : [])
                        }
                    }
                    .padding(.horizontal, SpeakITSpacing.screenMargin)
                }
                .padding(.top, 10)
                .padding(.bottom, 6)
                
                // Secondary Filter Bar: Native Gender Picker & Language Menu
                HStack(spacing: 10) {
                    Picker("Gender", selection: $selectedGender) {
                        Text("All").tag("ALL")
                        Text("Female").tag("FEMALE")
                        Text("Male").tag("MALE")
                    }
                    .pickerStyle(.segmented)
                    .onChange(of: selectedGender) { _, _ in
                        HapticManager.shared.selection()
                    }
                    
                    Menu {
                        Button(action: { selectedLanguage = "ALL" }) {
                            if selectedLanguage == "ALL" {
                                Label("All Languages", systemImage: "checkmark")
                            } else {
                                Text("All Languages")
                            }
                        }
                        Divider()
                        ForEach(availableLanguages, id: \.self) { lang in
                            Button(action: { selectedLanguage = lang }) {
                                if selectedLanguage == lang {
                                    Label(lang, systemImage: "checkmark")
                                } else {
                                    Text(lang)
                                }
                            }
                        }
                    } label: {
                        HStack(spacing: 4) {
                            Image(systemName: "globe")
                                .font(.speakitCaption.weight(.semibold))
                            Text(selectedLanguage == "ALL" ? "Language" : selectedLanguage)
                                .font(.speakitCaption.weight(isSelectedLanguageActive ? .bold : .semibold))
                                .lineLimit(1)
                            Image(systemName: "chevron.down")
                                .font(.speakitCaptionSmall.weight(.semibold))
                        }
                        .padding(.horizontal, 12)
                        .frame(minHeight: SpeakITSpacing.minTouchTarget)
                        .background(selectedLanguage == "ALL" ? Color.speakitCardSurface : Color.speakitPrimary)
                        .foregroundColor(selectedLanguage == "ALL" ? Color.speakitTextPrimary : .white)
                        .clipShape(Capsule())
                        .overlay(
                            Capsule()
                                .stroke(selectedLanguage == "ALL" ? Color.speakitBorder : Color.speakitPrimary, lineWidth: 1)
                        )
                    }
                    .accessibilityLabel("Filter by language: \(selectedLanguage == "ALL" ? "All Languages" : selectedLanguage)")
                }
                .padding(.horizontal, SpeakITSpacing.screenMargin)
                .padding(.top, 4)
                .padding(.bottom, 8)
                
                // Offline/Load Notice (only when live fetch fails)
                if let voicesLoadError = voicesLoadError {
                    HStack(spacing: 8) {
                        Image(systemName: "wifi.slash")
                            .font(.speakitCaption)
                            .foregroundColor(Color.speakitWarning)
                        Text(voicesLoadError)
                            .font(.speakitCaption)
                            .foregroundColor(Color.speakitTextSecondary)
                        Spacer()
                        Button("Retry") {
                            Task { await loadVoicesFromBackend() }
                        }
                        .font(.speakitCaption.weight(.bold))
                        .foregroundColor(Color.speakitAccentText)
                        .frame(minHeight: SpeakITSpacing.minTouchTarget)
                    }
                    .padding(.horizontal, SpeakITSpacing.screenMargin)
                }
                
                // Sub-header with Results Count and Clear Button
                HStack {
                    Text("\(filteredVoices.count) voices")
                        .font(.speakitCaption.weight(.semibold))
                        .foregroundColor(Color.speakitTextSecondary)
                    
                    if hasActiveFilters {
                        Text("• Filtered")
                            .font(.speakitCaption.weight(.bold))
                            .foregroundColor(Color.speakitAccentText)
                    }
                    
                    Spacer()
                    
                    if hasActiveFilters {
                        Button(action: {
                            HapticManager.shared.selection()
                            withAnimation(.easeInOut(duration: 0.15)) {
                                resetFilters()
                            }
                        }) {
                            HStack(spacing: 4) {
                                Image(systemName: "arrow.counterclockwise")
                                Text("Reset")
                            }
                            .font(.speakitCaption.weight(.bold))
                            .foregroundColor(Color.speakitAccentText)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .frame(minHeight: SpeakITSpacing.minTouchTarget)
                            .background(Color.speakitBadgeBackground)
                            .clipShape(Capsule())
                        }
                        .buttonStyle(.plain)
                        .transition(.opacity)
                    }
                }
                .padding(.horizontal, SpeakITSpacing.screenMargin)
                .padding(.bottom, 6)
                
                // Middle Content: Expanding List or Empty State
                if filteredVoices.isEmpty {
                    VStack(spacing: 14) {
                        Spacer()
                        Image(systemName: "speaker.slash")
                            .font(.speakitTitleLarge)
                            .foregroundColor(Color.speakitTextTertiary)
                            .accessibilityHidden(true)
                        Text("No matching voices")
                            .font(.speakitHeadline)
                            .foregroundColor(Color.speakitTextPrimary)
                        Text("Try adjusting your filters or search keywords.")
                            .font(.speakitSecondary)
                            .foregroundColor(Color.speakitTextSecondary)
                            .multilineTextAlignment(.center)
                            .padding(.horizontal, 32)
                        Button(action: {
                            withAnimation(.easeInOut(duration: 0.15)) {
                                resetFilters()
                            }
                        }) {
                            HStack(spacing: 4) {
                                Image(systemName: "arrow.counterclockwise")
                                Text("Reset All Filters")
                            }
                            .font(.speakitSecondary.weight(.bold))
                            .foregroundColor(Color.speakitAccentText)
                            .padding(.horizontal, 18)
                            .frame(minHeight: SpeakITSpacing.minTouchTarget)
                            .background(Color.speakitBadgeBackground)
                            .clipShape(Capsule())
                        }
                        Spacer()
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                } else {
                    ScrollView {
                        LazyVStack(spacing: 10) {
                            ForEach(filteredVoices) { voice in
                                let isLocked = (appState.currentUser?.effectivePlanType ?? .free) < voice.requiresPlan
                                SpeakITVoiceRow(
                                    voice: voice,
                                    isSelected: tempSelectedVoice.id == voice.id,
                                    isLocked: isLocked,
                                    onSelect: {
                                        if isLocked {
                                            showPaywall = true
                                        } else {
                                            tempSelectedVoice = voice
                                        }
                                    },
                                    onPreview: {
                                        if let rawURL = voice.previewURL, let previewURL = URL(string: rawURL) {
                                            AudioPlayerManager.shared.loadAndPlay(
                                                url: previewURL,
                                                title: voice.name,
                                                subtitle: voice.engineDisplayName
                                            )
                                        }
                                    }
                                )
                            }
                        }
                        .padding(.horizontal, SpeakITSpacing.screenMargin)
                        .padding(.top, 4)
                        .padding(.bottom, 16)
                    }
                }
                
                // Bottom Action Button
                SpeakITButton(
                    title: "Select Voice",
                    style: .primary
                ) {
                    selectedVoice = tempSelectedVoice
                    dismiss()
                }
                .accessibilityIdentifier("voices.useVoice")
                .padding(.horizontal, SpeakITSpacing.screenMargin)
                .padding(.bottom, 24)
                .padding(.top, 8)
            }
            .background(Color.speakitScreenBackground.ignoresSafeArea())
            .navigationTitle("Select Voice")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") {
                        dismiss()
                    }
                }
            }
            .sheet(isPresented: $showPaywall) {
                SubscriptionPaywallView()
            }
            .task {
                await loadVoicesFromBackend()
            }
        }
    }
    
    private var isSelectedLanguageActive: Bool {
        selectedLanguage != "ALL"
    }
    
    private var hasActiveFilters: Bool {
        selectedCategory != .all || selectedGender != "ALL" || selectedLanguage != "ALL" || !searchText.isEmpty
    }
    
    private func resetFilters() {
        selectedCategory = .all
        selectedGender = "ALL"
        selectedLanguage = "ALL"
        searchText = ""
    }
    
    private func validateLanguageSelection() {
        if selectedLanguage != "ALL" && !availableLanguages.contains(selectedLanguage) {
            selectedLanguage = "ALL"
        }
    }
    
    private var availableLanguages: [String] {
        let baseVoices: [Voice]
        switch selectedCategory {
        case .all:
            baseVoices = voices
        default:
            baseVoices = voices.filter { $0.matchesCategory(selectedCategory) }
        }
        let list = Set(baseVoices.map { voice in
            voice.languageName.isEmpty ? voice.languageCode : voice.languageName
        })
        return list.sorted()
    }
    
    private var filteredVoices: [Voice] {
        voices.filter { voice in
            let matchesCategory = voice.matchesCategory(selectedCategory)
            
            let matchesSearch = searchText.isEmpty ||
                voice.name.localizedCaseInsensitiveContains(searchText) ||
                voice.languageName.localizedCaseInsensitiveContains(searchText) ||
                voice.languageCode.localizedCaseInsensitiveContains(searchText) ||
                voice.engineDisplayName.localizedCaseInsensitiveContains(searchText)
            
            let matchesGender: Bool
            if selectedGender == "ALL" {
                matchesGender = true
            } else {
                let g = voice.gender.trimmingCharacters(in: .whitespaces).uppercased()
                matchesGender = (g == selectedGender)
            }
            
            let matchesLanguage: Bool
            if selectedLanguage == "ALL" {
                matchesLanguage = true
            } else {
                matchesLanguage = voice.languageName.caseInsensitiveCompare(selectedLanguage) == .orderedSame ||
                                  voice.languageCode.caseInsensitiveCompare(selectedLanguage) == .orderedSame
            }
            
            return matchesCategory && matchesSearch && matchesGender && matchesLanguage
        }
    }
    
    private func loadVoicesFromBackend() async {
        do {
            let fetchedVoices: [Voice] = try await HTTPClient.shared.request(.voices)
            if !fetchedVoices.isEmpty {
                await MainActor.run {
                    self.voices = fetchedVoices
                    self.voicesLoadError = nil
                }
            }
        } catch {
            await MainActor.run {
                self.voicesLoadError = "Could not refresh voice catalog. Showing built-in voices."
            }
        }
    }
}

#Preview {
    VoiceCatalogSheet(selectedVoice: .constant(Voice.samples[0]))
        .environment(AppState.shared)
}
