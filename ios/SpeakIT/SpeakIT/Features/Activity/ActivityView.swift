//
//  ActivityView.swift
//  SpeakIT
//
//  Activity and history hub matching 06_Activity.svg.
//

import SwiftUI

struct ActivityView: View {
    @Environment(AppState.self) private var appState
    
    @State private var historyItems: [HistoryItem] = []
    @State private var isLoadingInitial: Bool = false
    @State private var isLoadingMore: Bool = false
    @State private var currentPage: Int = 0
    @State private var hasMorePages: Bool = true
    @State private var showClearConfirmation: Bool = false
    
    @State private var pageSize: Int = 5
    private let pageSizeOptions: [Int] = [5, 10, 20]
    
    enum ActivityFilter: String, CaseIterable, Identifiable {
        case all = "ALL"
        case translate = "TRANSLATE"
        case transcribe = "TRANSCRIBE"
        case liveChat = "LIVE"
        
        var id: String { rawValue }
        
        var displayName: String {
            switch self {
            case .all: return "All"
            case .translate: return "Speak"
            case .transcribe: return "Transcribe"
            case .liveChat: return "Live Chat"
            }
        }
    }
    
    @State private var selectedFilter: ActivityFilter = .all
    @State private var selectedLiveChatItem: HistoryItem? = nil
    
    @State private var selectedHistoryItem: HistoryItem? = nil
    @State private var isSelectionMode: Bool = false
    @State private var selectedItemIds: Set<Int64> = []
    @State private var showDeleteSelectedConfirmation: Bool = false
    @State private var isDeletingSelected: Bool = false
    @State private var isClearingAll: Bool = false
    @State private var historyLoadError: String? = nil
    @State private var usageAnalytics: UsageAnalytics? = nil
    @State private var showDayWiseBreakdown: Bool = true
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    
    // Audio Playback Tracking (Lazy-loading on click)
    @State private var playerManager = AudioPlayerManager.shared
    @State private var playingItemId: Int64? = nil
    @State private var loadingItemId: Int64? = nil
    @State private var errorMessage: String? = nil
    
    var body: some View {
        ScrollView {
                LazyVStack(alignment: .leading, spacing: 18) {
                    // Header Row
                    HStack {
                        Text("Activity")
                            .font(.speakitTitleLarge)
                            .foregroundColor(Color.speakitTextPrimary)
                        
                        Spacer()
                        
                        Button(action: {
                            HapticManager.shared.selection()
                            appState.selectedTab = 4
                        }) {
                            Image(systemName: "gearshape")
                                .font(.speakitTitleSection)
                                .foregroundColor(Color.speakitTextSecondary)
                                .frame(width: SpeakITSpacing.minTouchTarget, height: SpeakITSpacing.minTouchTarget)
                                .contentShape(Rectangle())
                        }
                        .accessibilityLabel("Profile & Settings")
                        .accessibilityIdentifier("profile.settings")
                    }
                    .padding(.top, 8)
                    
                    // Plan & Quota Card
                    if let user = appState.currentUser {
                        let effectiveLimit = appState.effectiveCharacterLimit(for: user)
                        let effectiveRemaining = appState.effectiveRemainingCharacters(for: user)
                        let effectivePct = effectiveLimit > 0 ? min(1.0, Double(user.charactersUsed) / Double(effectiveLimit)) : 0
                        let dailyRows = resolvedDailyUsageRows
                        let dayWiseAvg = resolvedDayWiseAverage(user: user, dailyRows: dailyRows)
                        
                        VStack(alignment: .leading, spacing: 10) {
                            HStack(spacing: 8) {
                                if user.isPlanExpired {
                                    HStack(spacing: 5) {
                                        Image(systemName: "exclamationmark.triangle.fill")
                                            .font(.speakitCaptionSmall)
                                        Text("\(user.planType.displayName) Expired • Free Tier Active")
                                            .font(.speakitCaptionSmall.weight(.bold))
                                    }
                                    .foregroundColor(Color.speakitWarning)
                                    
                                    Spacer()
                                    
                                    Button("Renew") {
                                        HapticManager.shared.light()
                                        appState.showPaywallSheet = true
                                    }
                                    .font(.speakitCaption.weight(.bold))
                                    .foregroundColor(Color.speakitAccentText)
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 6)
                                    .background(Color.speakitBadgeBackground)
                                    .clipShape(Capsule())
                                    .frame(minHeight: SpeakITSpacing.minTouchTarget)
                                    .contentShape(Rectangle())
                                } else {
                                    Text(user.effectivePlanType.displayName)
                                        .font(.speakitCaptionSmall.weight(.bold))
                                        .foregroundColor(Color.speakitAccentText)
                                    
                                    Spacer()
                                }
                            }
                            
                            Text("\(user.charactersUsed.formatted()) / \(effectiveLimit.formatted())")
                                .font(.speakitTitleSection.monospacedDigit())
                                .foregroundColor(Color.speakitTextPrimary)
                            
                            ProgressView(value: effectivePct)
                                .tint(user.isPlanExpired ? Color.speakitWarning : Color.speakitPrimary)
                            
                            HStack {
                                Text("\(effectiveRemaining.formatted()) remaining")
                                    .font(.speakitCaption.weight(.semibold).monospacedDigit())
                                    .foregroundColor(Color.speakitTextSecondary)
                                
                                Spacer()
                                
                                Text("\(Int(effectivePct * 100))% used")
                                    .font(.speakitCaption.weight(.bold).monospacedDigit())
                                    .foregroundColor(Color.speakitAccentText)
                            }
                            
                            if usageAnalytics != nil || !dailyRows.isEmpty || user.isPlanExpired || user.planExpiry != nil {
                                Divider()
                                    .background(Color.speakitBorder)
                                    .padding(.vertical, 4)
                                
                                HStack {
                                    Label("Avg. Usage: \(dayWiseAvg.formatted()) chars/day", systemImage: "chart.line.uptrend.xyaxis")
                                        .font(.speakitCaptionSmall.weight(.semibold).monospacedDigit())
                                        .foregroundColor(Color.speakitWarning)
                                    
                                    Spacer()
                                    
                                    if user.isPlanExpired {
                                        Text(user.formattedExpiry.map { "Expired \($0)" } ?? "Plan Expired")
                                            .font(.speakitCaptionSmall.weight(.semibold))
                                            .foregroundColor(Color.speakitDestructive)
                                    } else if user.planType != .free {
                                        if user.expiresToday {
                                            Text("Expires today")
                                                .font(.speakitCaptionSmall.weight(.semibold))
                                                .foregroundColor(Color.speakitWarning)
                                        } else if let days = user.daysRemaining {
                                            Text("Renews in \(days)d")
                                                .font(.speakitCaptionSmall.weight(.medium))
                                                .foregroundColor(Color.speakitTextSecondary)
                                        }
                                    } else if let analytics = usageAnalytics, analytics.daysRemainingInMonth > 0 {
                                        Text("Resets in \(analytics.daysRemainingInMonth)d")
                                            .font(.speakitCaptionSmall.weight(.medium))
                                            .foregroundColor(Color.speakitTextSecondary)
                                    }
                                }
                            }
                            
                            // Day-wise Usage Breakdown
                            if !dailyRows.isEmpty {
                                Divider()
                                    .background(Color.speakitBorder)
                                    .padding(.top, 2)
                                
                                Button(action: {
                                    HapticManager.shared.light()
                                    withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.2)) {
                                        showDayWiseBreakdown.toggle()
                                    }
                                }) {
                                    HStack {
                                        Text("Day-wise Usage")
                                            .font(.speakitCaption.weight(.bold))
                                            .foregroundColor(Color.speakitTextPrimary)
                                        
                                        Spacer()
                                        
                                        Image(systemName: showDayWiseBreakdown ? "chevron.up" : "chevron.down")
                                            .font(.speakitCaptionSmall.weight(.semibold))
                                            .foregroundColor(Color.speakitTextSecondary)
                                    }
                                    .frame(minHeight: SpeakITSpacing.minTouchTarget)
                                    .contentShape(Rectangle())
                                }
                                .buttonStyle(.plain)
                                .accessibilityLabel("Day-wise Usage Breakdown")
                                
                                if showDayWiseBreakdown {
                                    let visibleDays = Array(dailyRows.prefix(7))
                                    let peakChars = max(1, visibleDays.map(\.charactersUsed).max() ?? 1)
                                    
                                    VStack(spacing: 8) {
                                        ForEach(visibleDays) { day in
                                            HStack(spacing: 10) {
                                                Text(day.displayLabel)
                                                    .font(.speakitCaptionSmall.weight(.medium))
                                                    .foregroundColor(Color.speakitTextSecondary)
                                                    .frame(minWidth: 68, alignment: .leading)
                                                
                                                ProgressView(value: min(1.0, Double(day.charactersUsed) / Double(peakChars)))
                                                    .tint(Color.speakitPrimary)
                                                
                                                Text("\(day.charactersUsed.formatted()) chars")
                                                    .font(.speakitCaptionSmall.weight(.semibold).monospacedDigit())
                                                    .foregroundColor(Color.speakitTextPrimary)
                                                    .frame(minWidth: 76, alignment: .trailing)
                                            }
                                            .accessibilityElement(children: .combine)
                                            .accessibilityLabel("\(day.displayLabel): \(day.charactersUsed) characters across \(day.requestsCount) requests")
                                        }
                                    }
                                    .padding(.top, 2)
                                }
                            }
                        }
                        .padding(18)
                        .background(Color.speakitCardSurface)
                        .cornerRadius(18)
                        .overlay(
                            RoundedRectangle(cornerRadius: 18)
                                .stroke(user.isPlanExpired ? Color.speakitWarning.opacity(0.45) : Color.speakitBorder, lineWidth: 1)
                        )
                        .accessibilityIdentifier("activity.quota")
                    } else {
                        HStack(spacing: 12) {
                            Text("Account quota unavailable")
                                .font(.speakitSecondary)
                                .foregroundColor(Color.speakitTextSecondary)
                            Spacer()
                            Button("Refresh") {
                                Task { await appState.loadCurrentUser() }
                            }
                            .font(.speakitSecondary.weight(.semibold))
                            .foregroundColor(Color.speakitAccentText)
                            .frame(minHeight: SpeakITSpacing.minTouchTarget)
                        }
                        .padding(18)
                        .background(Color.speakitCardSurface)
                        .cornerRadius(18)
                        .overlay(
                            RoundedRectangle(cornerRadius: 18)
                                .stroke(Color.speakitBorder, lineWidth: 1)
                        )
                        .accessibilityIdentifier("activity.quota")
                    }
                    
                    // Section Header with Edit/Select Toggle
                    HStack(spacing: 8) {
                        Text("History")
                            .font(.speakitTitleSection)
                            .foregroundColor(Color.speakitTextPrimary)
                        
                        Spacer()
                        
                        if isSelectionMode {
                            let visibleIds = Set(filteredHistoryItems.map(\.id))
                            let allVisibleSelected = !visibleIds.isEmpty && visibleIds.isSubset(of: selectedItemIds)
                            Button(action: {
                                HapticManager.shared.selection()
                                if allVisibleSelected {
                                    selectedItemIds.subtract(visibleIds)
                                } else {
                                    selectedItemIds.formUnion(visibleIds)
                                }
                            }) {
                                Text(allVisibleSelected ? "Deselect All" : "Select All")
                                    .font(.speakitCaption.weight(.semibold))
                                    .foregroundColor(Color.speakitAccentText)
                                    .frame(minHeight: SpeakITSpacing.minTouchTarget)
                                    .contentShape(Rectangle())
                            }
                            
                            Button(action: {
                                HapticManager.shared.selection()
                                withAnimation {
                                    isSelectionMode = false
                                    selectedItemIds.removeAll()
                                }
                            }) {
                                Text("Done")
                                    .font(.speakitCaption.weight(.bold))
                                    .foregroundColor(Color.speakitAccentText)
                                    .padding(.horizontal, 12)
                                    .frame(minHeight: SpeakITSpacing.minTouchTarget)
                                    .background(Color.speakitBadgeBackground)
                                    .clipShape(Capsule())
                            }
                        } else if !filteredHistoryItems.isEmpty {
                            Button(action: {
                                HapticManager.shared.selection()
                                withAnimation {
                                    isSelectionMode = true
                                    selectedItemIds.removeAll()
                                }
                            }) {
                                Text("Select")
                                    .font(.speakitCaption.weight(.semibold))
                                    .foregroundColor(Color.speakitAccentText)
                                    .frame(minHeight: SpeakITSpacing.minTouchTarget)
                                    .padding(.horizontal, 6)
                                    .contentShape(Rectangle())
                            }
                            
                            Button(action: {
                                showClearConfirmation = true
                            }) {
                                Text("Clear All")
                                    .font(.speakitCaption.weight(.semibold))
                                    .foregroundColor(Color.speakitDestructive)
                                    .frame(minHeight: SpeakITSpacing.minTouchTarget)
                                    .padding(.horizontal, 6)
                                    .contentShape(Rectangle())
                            }
                            .disabled(isClearingAll)
                        }
                    }
                    .padding(.top, 8)
                    
                    // Filter Segmented Control
                    Picker("Filter Activity", selection: $selectedFilter) {
                        ForEach(ActivityFilter.allCases) { filter in
                            Text(filter.displayName).tag(filter)
                        }
                    }
                    .pickerStyle(.segmented)
                    .onChange(of: selectedFilter) { _, _ in
                        HapticManager.shared.selection()
                    }
                    
                    // History List with Paginated LazyVStack
                    if isLoadingInitial && historyItems.isEmpty {
                        HStack {
                            Spacer()
                            ProgressView("Loading history…")
                                .font(.speakitSecondary.weight(.medium))
                                .foregroundColor(Color.speakitTextSecondary)
                                .padding(.vertical, 32)
                            Spacer()
                        }
                    } else if let loadErr = historyLoadError, historyItems.isEmpty {
                        SpeakITEmptyState(
                            icon: "wifi.slash",
                            title: "Unable to Load History",
                            description: loadErr,
                            buttonTitle: "Retry"
                        ) {
                            Task { await loadInitialHistory() }
                        }
                    } else if filteredHistoryItems.isEmpty {
                        SpeakITEmptyState(
                            icon: emptyStateIcon,
                            title: emptyStateTitle,
                            description: emptyStateDescription
                        )
                    } else {
                        LazyVStack(spacing: 10) {
                            ForEach(filteredHistoryItems) { item in
                                if item.isLiveChat {
                                    liveChatHistoryCard(item)
                                } else {
                                    SpeakITHistoryRow(
                                        item: item,
                                        isPlaying: (playingItemId == item.id) && playerManager.isPlaying,
                                        isLoading: loadingItemId == item.id,
                                        isSelectionMode: isSelectionMode,
                                        isSelected: selectedItemIds.contains(item.id),
                                        onSelect: {
                                            toggleSelection(for: item.id)
                                        },
                                        onTap: {
                                            selectedHistoryItem = item
                                        },
                                        onPlay: {
                                            playHistoryItem(item)
                                        }
                                    )
                                }
                            }
                            
                            // Controlled Pagination Footer
                            if isLoadingMore {
                                HStack(spacing: 8) {
                                    ProgressView()
                                        .scaleEffect(0.85)
                                    Text("Loading next \(pageSize)…")
                                        .font(.speakitCaption.weight(.medium))
                                        .foregroundColor(Color.speakitTextSecondary)
                                }
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 14)
                            } else if hasMorePages {
                                HStack(spacing: 10) {
                                    Button(action: {
                                        HapticManager.shared.light()
                                        Task {
                                            await loadNextPage()
                                        }
                                    }) {
                                        HStack(spacing: 6) {
                                            Image(systemName: "arrow.down.circle.fill")
                                            Text("Load More")
                                        }
                                        .font(.speakitSecondary.weight(.semibold))
                                        .foregroundColor(Color.speakitAccentText)
                                        .padding(.horizontal, 16)
                                        .frame(minHeight: SpeakITSpacing.minTouchTarget)
                                        .background(Color.speakitBadgeBackground)
                                        .clipShape(Capsule())
                                    }
                                    .buttonStyle(.plain)
                                    
                                    pageSizeMenu
                                }
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 10)
                            } else if historyItems.count >= pageSize {
                                HStack(spacing: 12) {
                                    Text("Showing \(historyItems.count) items")
                                        .font(.speakitCaptionSmall.weight(.medium))
                                        .foregroundColor(Color.speakitTextTertiary)
                                    
                                    pageSizeMenu
                                }
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                            }
                        }
                        .accessibilityIdentifier("activity.history")
                    }
                }
                .padding(.horizontal, SpeakITSpacing.screenMargin)
                .padding(.bottom, 24)
            }
            .background(Color.speakitScreenBackground.ignoresSafeArea())
            .refreshable {
                await refreshAll()
            }
            .safeAreaInset(edge: .bottom) {
                if isSelectionMode {
                    selectionActionBar
                }
            }
            .sheet(item: $selectedHistoryItem) { item in
                HistoryDetailView(item: item) { deletedItem in
                    withAnimation {
                        historyItems.removeAll { $0.id == deletedItem.id }
                    }
                }
            }
            .sheet(item: $selectedLiveChatItem) { item in
                LiveChatDetailView(item: item)
            }
            .alert("Delete Selected Items", isPresented: $showDeleteSelectedConfirmation) {
                Button("Cancel", role: .cancel) {}
                Button("Delete", role: .destructive) {
                    deleteSelectedItems()
                }
            } message: {
                Text("Are you sure you want to permanently delete \(selectedItemIds.count) generation(s) from your history? This action cannot be undone.")
            }
            .alert("Clear History", isPresented: $showClearConfirmation) {
                Button("Cancel", role: .cancel) {}
                Button("Clear All", role: .destructive) {
                    clearAllHistory()
                }
            } message: {
                Text("Are you sure you want to permanently clear your generation history?")
            }
            .task(id: selectedFilter) {
                historyItems.removeAll()
                await loadInitialHistory()
                await appState.loadCurrentUser()
                await loadUsageAnalytics()
                appState.isHistoryDirty = false
            }
            .onAppear {
                Task {
                    await loadUsageAnalytics()
                }
                if appState.isHistoryDirty {
                    Task {
                        await loadInitialHistory()
                        await appState.loadCurrentUser()
                        appState.isHistoryDirty = false
                    }
                }
            }
            .speakITToast(message: $errorMessage, style: .error, bottomPadding: 20)
    }
    
    // MARK: - Multiselect Floating Bar
    private var selectionActionBar: some View {
        HStack(spacing: 12) {
            Text("\(selectedItemIds.count) of \(filteredHistoryItems.count) selected")
                .font(.speakitSecondary.weight(.medium))
                .foregroundColor(Color.speakitTextSecondary)
            
            Spacer()
            
            Button(action: {
                showDeleteSelectedConfirmation = true
            }) {
                HStack(spacing: 6) {
                    if isDeletingSelected {
                        ProgressView()
                            .tint(.white)
                            .scaleEffect(0.8)
                    } else {
                        Image(systemName: "trash.fill")
                            .font(.speakitCaption)
                    }
                    Text(selectedItemIds.isEmpty ? "Delete" : "Delete (\(selectedItemIds.count))")
                        .font(.speakitSecondary.weight(.bold))
                }
                .foregroundColor(selectedItemIds.isEmpty ? Color.speakitTextTertiary : .white)
                .padding(.horizontal, 16)
                .frame(minHeight: SpeakITSpacing.minTouchTarget)
                .background(selectedItemIds.isEmpty ? Color.gray.opacity(0.18) : Color.speakitDestructive)
                .clipShape(Capsule())
            }
            .disabled(selectedItemIds.isEmpty || isDeletingSelected)
        }
        .padding(.horizontal, 18)
        .padding(.vertical, 10)
        .background(Color.speakitCardSurface)
        .cornerRadius(18)
        .shadow(color: Color.black.opacity(0.08), radius: 10, y: 4)
        .overlay(
            RoundedRectangle(cornerRadius: 18)
                .stroke(Color.speakitBorder, lineWidth: 1)
        )
        .padding(.horizontal, SpeakITSpacing.screenMargin)
        .padding(.bottom, 8)
        .transition(reduceMotion ? .opacity : .move(edge: .bottom).combined(with: .opacity))
    }
    
    // MARK: - Page Size Selector Menu
    private var pageSizeMenu: some View {
        Menu {
            ForEach(pageSizeOptions, id: \.self) { size in
                Button(action: { changePageSize(to: size) }) {
                    if pageSize == size {
                        Label("\(size) items", systemImage: "checkmark")
                    } else {
                        Text("\(size) items")
                    }
                }
            }
        } label: {
            HStack(spacing: 6) {
                Image(systemName: "slider.horizontal.3")
                Text("\(pageSize) per page")
                Image(systemName: "chevron.down")
                    .font(.speakitCaptionSmall.weight(.bold))
            }
            .font(.speakitSecondary.weight(.semibold))
            .foregroundColor(Color.speakitAccentText)
            .padding(.horizontal, 16)
            .frame(minHeight: SpeakITSpacing.minTouchTarget)
            .background(Color.speakitBadgeBackground)
            .clipShape(Capsule())
        }
        .accessibilityIdentifier("activity.pageSizeSelector")
    }
    
    // MARK: - Filtered Items & Empty States
    private var filteredHistoryItems: [HistoryItem] {
        switch selectedFilter {
        case .all:
            return historyItems
        case .translate:
            return historyItems.filter { $0.isTTS }
        case .transcribe:
            return historyItems.filter { $0.isSTT }
        case .liveChat:
            return historyItems.filter { $0.isLiveChat }
        }
    }
    
    private var emptyStateIcon: String {
        switch selectedFilter {
        case .all: return "clock.arrow.circlepath"
        case .translate: return "waveform"
        case .transcribe: return "mic.fill"
        case .liveChat: return "bubble.left.and.bubble.right.fill"
        }
    }
    
    private var emptyStateTitle: String {
        switch selectedFilter {
        case .all: return "No Activity Yet"
        case .translate: return "No Speech Items"
        case .transcribe: return "No Transcriptions"
        case .liveChat: return "No Live Sessions"
        }
    }
    
    private var emptyStateDescription: String {
        switch selectedFilter {
        case .all: return "Your generated speech, transcriptions, and live conversations will appear here."
        case .translate: return "Synthesize speech in the Speak tab to view your generation history."
        case .transcribe: return "Transcribe audio files or speech in the Transcribe tab to see records."
        case .liveChat: return "Start a Face-to-Face conversation in Live mode to save dialogue logs."
        }
    }
    
    // MARK: - Live Chat History Card
    private func liveChatHistoryCard(_ item: HistoryItem) -> some View {
        let isSelected = selectedItemIds.contains(item.id)
        let turns = item.liveChatTurnCount
        
        return HStack(spacing: 10) {
            if isSelectionMode {
                Button(action: {
                    HapticManager.shared.selection()
                    toggleSelection(for: item.id)
                }) {
                    Image(systemName: isSelected ? "checkmark.circle.fill" : "circle")
                        .font(.speakitTitleSection)
                        .foregroundColor(isSelected ? Color.speakitAccentText : Color.speakitTextTertiary)
                        .frame(width: SpeakITSpacing.minTouchTarget, height: SpeakITSpacing.minTouchTarget)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(isSelected ? "Deselect \(item.liveChatTitle)" : "Select \(item.liveChatTitle)")
            } else {
                ZStack {
                    Circle()
                        .fill(Color.speakitBadgeBackground)
                        .frame(width: 36, height: 36)
                    
                    Image(systemName: "bubble.left.and.bubble.right.fill")
                        .font(.speakitCaption.weight(.bold))
                        .foregroundColor(Color.speakitAccentText)
                }
                .frame(width: SpeakITSpacing.minTouchTarget, height: SpeakITSpacing.minTouchTarget)
                .accessibilityHidden(true)
            }
            
            Button(action: {
                if isSelectionMode {
                    HapticManager.shared.selection()
                    toggleSelection(for: item.id)
                } else {
                    HapticManager.shared.light()
                    selectedLiveChatItem = item
                }
            }) {
                HStack(spacing: 8) {
                    VStack(alignment: .leading, spacing: 3) {
                        Text(item.liveChatTitle)
                            .font(.speakitSecondary.weight(.semibold))
                            .foregroundColor(Color.speakitTextPrimary)
                            .lineLimit(1)
                        
                        HStack(spacing: 6) {
                            Text("\(turns) \(turns == 1 ? "turn" : "turns")")
                                .font(.speakitCaptionSmall.weight(.medium))
                                .foregroundColor(Color.speakitTextSecondary)
                            
                            Text("•")
                                .font(.speakitCaptionSmall)
                                .foregroundColor(Color.speakitTextTertiary)
                            
                            Text("Live Session")
                                .font(.speakitCaptionSmall.weight(.bold))
                                .foregroundColor(Color.speakitAccentText)
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2)
                                .background(Color.speakitBadgeBackground)
                                .clipShape(Capsule())
                        }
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
            .accessibilityLabel("\(item.liveChatTitle), \(turns) turns, \(item.formattedDate)")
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
    
    private func toggleSelection(for itemId: Int64) {
        if selectedItemIds.contains(itemId) {
            selectedItemIds.remove(itemId)
        } else {
            selectedItemIds.insert(itemId)
        }
    }
    
    private func clearAllHistory() {
        isClearingAll = true
        Task {
            do {
                struct EmptyResponse: Codable {}
                let _: EmptyResponse = try await HTTPClient.shared.request(.clearAllHistory, method: "DELETE")
                await MainActor.run {
                    isClearingAll = false
                    withAnimation {
                        historyItems.removeAll()
                        currentPage = 0
                        hasMorePages = false
                    }
                    HapticManager.shared.success()
                }
            } catch {
                await MainActor.run {
                    isClearingAll = false
                    errorMessage = error.userFriendlyMessage
                    HapticManager.shared.error()
                }
            }
        }
    }
    
    private func deleteSelectedItems() {
        guard !selectedItemIds.isEmpty else { return }
        let idsToDelete = Array(selectedItemIds)
        isDeletingSelected = true
        
        Task {
            do {
                let bodyData = try JSONEncoder().encode(idsToDelete)
                let _: EmptyResponse = try await HTTPClient.shared.request(.deleteHistory, method: "DELETE", body: bodyData)
                
                await MainActor.run {
                    isDeletingSelected = false
                    withAnimation {
                        self.historyItems.removeAll { idsToDelete.contains($0.id) }
                        self.selectedItemIds.removeAll()
                        self.isSelectionMode = false
                    }
                    HapticManager.shared.success()
                }
            } catch {
                await MainActor.run {
                    isDeletingSelected = false
                    self.errorMessage = error.userFriendlyMessage
                    HapticManager.shared.error()
                }
            }
        }
    }
    
    private func playHistoryItem(_ item: HistoryItem) {
        // 1. Toggle Play / Pause if this item is already active
        if playingItemId == item.id {
            if playerManager.isPlaying {
                playerManager.pause()
            } else {
                playerManager.play()
            }
            return
        }
        
        // 2. If already loading this item, prevent duplicate network requests
        if loadingItemId == item.id {
            return
        }
        
        // 3. Check for local memory URL (e.g. freshly synthesized in this session)
        if let localURL = item.localAudioURL, FileManager.default.fileExists(atPath: localURL.path) {
            playingItemId = item.id
            playerManager.loadAndPlay(url: localURL, title: item.textSnippet, subtitle: item.subtitle)
            return
        }
        
        // 4. Two-Tier Audio Cache: Check persistent local disk cache (<Caches>/AudioHistory/history_{id}.mp3)
        let cacheDir = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask).first!
            .appendingPathComponent("AudioHistory", isDirectory: true)
        try? FileManager.default.createDirectory(at: cacheDir, withIntermediateDirectories: true)
        let cachedFileURL = cacheDir.appendingPathComponent("history_\(item.id).mp3")
        
        if FileManager.default.fileExists(atPath: cachedFileURL.path),
           let attrs = try? FileManager.default.attributesOfItem(atPath: cachedFileURL.path),
           let fileSize = attrs[.size] as? Int64, fileSize > 0 {
            // Fast Path: Already cached on disk -> Instant 0ms playback!
            playingItemId = item.id
            playerManager.loadAndPlay(url: cachedFileURL, title: item.textSnippet, subtitle: item.subtitle)
            return
        }
        
        // 5. On-Demand Lazy Download (Never pre-loaded in list view for maximum 120Hz performance)
        loadingItemId = item.id
        Task {
            do {
                var data: Data? = nil
                
                // Tier A: Direct zero-egress Cloudflare R2 CDN download if public URL is present
                if let urlStr = item.audioUrl, urlStr.hasPrefix("http"), let remoteURL = URL(string: urlStr) {
                    data = try? await HTTPClient.shared.downloadBinaryFromURL(remoteURL)
                }
                
                // Tier B: Fallback to authenticated backend streaming endpoint (/api/history/{id}/audio)
                if data == nil || data?.isEmpty == true {
                    data = try await HTTPClient.shared.downloadBinaryGet(.historyAudio(id: item.id))
                }
                
                guard let finalData = data, !finalData.isEmpty else {
                    throw APIError.missingData
                }
                
                // Persist to local disk cache for instant offline and future replay
                try finalData.write(to: cachedFileURL, options: .atomic)
                
                await MainActor.run {
                    if self.loadingItemId == item.id {
                        self.loadingItemId = nil
                        self.playingItemId = item.id
                        self.playerManager.loadAndPlay(
                            url: cachedFileURL,
                            title: item.textSnippet,
                            subtitle: item.subtitle
                        )
                    }
                }
            } catch {
                await MainActor.run {
                    if self.loadingItemId == item.id {
                        self.loadingItemId = nil
                    }
                    self.errorMessage = error.userFriendlyMessage
                    HapticManager.shared.error()
                }
            }
        }
    }
    
    private func changePageSize(to newSize: Int) {
        guard pageSize != newSize else { return }
        HapticManager.shared.selection()
        pageSize = newSize
        historyItems.removeAll()
        Task {
            await loadInitialHistory()
        }
    }
    
    private func refreshAll() async {
        // Refresh history, user profile and usage analytics concurrently
        async let userTask: Void = appState.loadCurrentUser()
        async let historyTask: Void = loadInitialHistory()
        async let analyticsTask: Void = loadUsageAnalytics()
        _ = await (userTask, historyTask, analyticsTask)
        appState.isHistoryDirty = false
    }

    private var resolvedDailyUsageRows: [DailyUsageEntry] {
        if let backendDaily = usageAnalytics?.dailyUsage, !backendDaily.isEmpty {
            return backendDaily
        }
        // Fallback aggregation from loaded history items when server returns legacy analytics payload
        let calendar = Calendar.current
        let keyFormatter = DateFormatter()
        keyFormatter.locale = Locale(identifier: "en_US_POSIX")
        keyFormatter.dateFormat = "yyyy-MM-dd"
        
        var grouped: [String: (chars: Int64, count: Int)] = [:]
        for item in historyItems {
            guard let date = item.parsedDate else { continue }
            let dayStart = calendar.startOfDay(for: date)
            let key = keyFormatter.string(from: dayStart)
            let current = grouped[key] ?? (0, 0)
            grouped[key] = (current.chars + Int64(max(0, item.characterCount)), current.count + 1)
        }
        return grouped
            .map { DailyUsageEntry(date: $0.key, charactersUsed: $0.value.chars, requestsCount: $0.value.count) }
            .sorted { $0.date > $1.date }
    }
    
    private func resolvedDayWiseAverage(user: User, dailyRows: [DailyUsageEntry]) -> Int {
        if let backendDaily = usageAnalytics?.dailyUsage, !backendDaily.isEmpty {
            let totalFromDays = backendDaily.reduce(Int64(0)) { $0 + $1.charactersUsed }
            return Int((Double(totalFromDays) / Double(backendDaily.count)).rounded())
        }
        if let analytics = usageAnalytics {
            return Int(analytics.burnRatePerDay.rounded())
        }
        if !dailyRows.isEmpty {
            let totalFromDays = dailyRows.reduce(Int64(0)) { $0 + $1.charactersUsed }
            return Int((Double(totalFromDays) / Double(dailyRows.count)).rounded())
        }
        let dayOfMonth = max(1, Calendar.current.component(.day, from: Date()))
        return Int((Double(user.charactersUsed) / Double(dayOfMonth)).rounded())
    }
    
    private func loadUsageAnalytics() async {
        if ProcessInfo.processInfo.arguments.contains("-mockAuth") {
            await MainActor.run {
                self.usageAnalytics = UsageAnalytics.sample
            }
            return
        }
        do {
            let analytics: UsageAnalytics = try await HTTPClient.shared.request(.usageAnalytics)
            await MainActor.run {
                self.usageAnalytics = analytics
            }
        } catch {
            print("Failed to load usage analytics: \(error)")
        }
    }
    
    private func loadInitialHistory() async {
        await MainActor.run {
            self.isLoadingInitial = true
            self.historyLoadError = nil
            self.currentPage = 0
            self.hasMorePages = true
        }
        
        do {
            let response: HistoryPageResponse = try await HTTPClient.shared.request(
                .history(page: 0, size: pageSize, type: selectedFilter.rawValue)
            )
            await MainActor.run {
                self.isLoadingInitial = false
                self.historyLoadError = nil
                if let items = response.content {
                    self.historyItems = items
                    self.hasMorePages = !response.isLastPage && (items.count == self.pageSize)
                } else {
                    if self.historyItems.isEmpty {
                        self.historyItems = []
                    }
                    self.hasMorePages = false
                }
            }
        } catch {
            await MainActor.run {
                self.isLoadingInitial = false
                if !(error is CancellationError) && (error as? URLError)?.code != .cancelled {
                    if self.historyItems.isEmpty {
                        self.historyLoadError = error.userFriendlyMessage
                        self.hasMorePages = false
                    } else {
                        self.errorMessage = error.userFriendlyMessage
                    }
                }
            }
        }
    }
    
    private func loadNextPage() async {
        guard !isLoadingMore && hasMorePages else { return }
        
        await MainActor.run {
            self.isLoadingMore = true
        }
        
        let nextPage = currentPage + 1
        
        do {
            let response: HistoryPageResponse = try await HTTPClient.shared.request(
                .history(page: nextPage, size: pageSize, type: selectedFilter.rawValue)
            )
            await MainActor.run {
                self.isLoadingMore = false
                if let newItems = response.content, !newItems.isEmpty {
                    let existingIds = Set(self.historyItems.map { $0.id })
                    let uniqueNewItems = newItems.filter { !existingIds.contains($0.id) }
                    self.historyItems.append(contentsOf: uniqueNewItems)
                    self.currentPage = nextPage
                    self.hasMorePages = !response.isLastPage && (newItems.count == self.pageSize)
                } else {
                    self.hasMorePages = false
                }
            }
        } catch {
            await MainActor.run {
                self.isLoadingMore = false
                self.errorMessage = error.userFriendlyMessage
                HapticManager.shared.error()
            }
        }
    }
}

private struct ActivityDummyCodable: Codable {}

// MARK: - Spring Boot Paged Response DTO
struct HistoryPageMetadata: Codable {
    let size: Int?
    let number: Int?
    let totalElements: Int?
    let totalPages: Int?
}

struct HistoryPageResponse: Codable {
    let content: [HistoryItem]?
    let page: HistoryPageMetadata?
    let totalPages: Int?
    let totalElements: Int?
    let last: Bool?
    let numberOfElements: Int?
    
    enum CodingKeys: String, CodingKey {
        case content, page, totalPages, totalElements, last, numberOfElements
    }
    
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.page = try? container.decode(HistoryPageMetadata.self, forKey: .page)
        self.totalPages = try? container.decode(Int.self, forKey: .totalPages)
        self.totalElements = try? container.decode(Int.self, forKey: .totalElements)
        self.last = try? container.decode(Bool.self, forKey: .last)
        self.numberOfElements = try? container.decode(Int.self, forKey: .numberOfElements)
        
        // Resilient array decoding: if any single item has unexpected structure, preserve all other items!
        if var contentArray = try? container.nestedUnkeyedContainer(forKey: .content) {
            var items: [HistoryItem] = []
            while !contentArray.isAtEnd {
                if let item = try? contentArray.decode(HistoryItem.self) {
                    items.append(item)
                } else {
                    _ = try? contentArray.decode(ActivityDummyCodable.self)
                }
            }
            self.content = items
        } else {
            self.content = try? container.decode([HistoryItem].self, forKey: .content)
        }
    }
    
    func encode(to encoder: Encoder) throws {
        var container = encoder.container(keyedBy: CodingKeys.self)
        try container.encodeIfPresent(content, forKey: .content)
        try container.encodeIfPresent(page, forKey: .page)
        try container.encodeIfPresent(totalPages, forKey: .totalPages)
        try container.encodeIfPresent(totalElements, forKey: .totalElements)
        try container.encodeIfPresent(last, forKey: .last)
        try container.encodeIfPresent(numberOfElements, forKey: .numberOfElements)
    }
    
    var isLastPage: Bool {
        if let l = last {
            return l
        }
        if let p = page, let num = p.number, let tp = p.totalPages {
            return num >= (tp - 1)
        }
        if let tp = totalPages, let num = page?.number {
            return num >= (tp - 1)
        }
        if let items = content {
            return items.isEmpty
        }
        return true
    }
}

#Preview {
    ActivityView()
        .environment(AppState.shared)
}
