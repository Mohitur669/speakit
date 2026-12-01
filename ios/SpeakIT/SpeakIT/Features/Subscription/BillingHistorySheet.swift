//
//  BillingHistorySheet.swift
//  SpeakIT
//
//  Sheet displaying past payment and subscription history matching backend payments/history endpoint.
//

import SwiftUI

struct BillingHistorySheet: View {
    @Environment(\.dismiss) private var dismiss
    
    @State private var items: [PaymentHistoryItem] = []
    @State private var isLoading: Bool = true
    @State private var errorMessage: String? = nil
    @State private var selectedReceiptItem: PaymentHistoryItem? = nil
    @State private var sheetDetent: PresentationDetent = .medium
    
    var body: some View {
        NavigationStack {
            Group {
                if isLoading {
                    VStack(spacing: 12) {
                        ProgressView()
                        Text("Loading payment history...")
                            .font(.speakitCaption)
                            .foregroundColor(Color.speakitTextSecondary)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                } else if let error = errorMessage {
                    VStack(spacing: 16) {
                        Image(systemName: "exclamationmark.triangle")
                            .font(.speakitTitleLarge)
                            .foregroundColor(Color.speakitError)
                        Text(error)
                            .font(.speakitSecondary)
                            .foregroundColor(Color.speakitTextSecondary)
                            .multilineTextAlignment(.center)
                            .padding(.horizontal, 32)
                        
                        Button("Retry") {
                            loadHistory()
                        }
                        .font(.speakitHeadline)
                        .foregroundColor(Color.speakitAccentText)
                        .frame(minWidth: SpeakITSpacing.minTouchTarget, minHeight: SpeakITSpacing.minTouchTarget)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                } else if items.isEmpty {
                    VStack(spacing: 12) {
                        Image(systemName: "creditcard")
                            .font(.speakitTitleLarge)
                            .foregroundColor(Color.speakitTextTertiary)
                        Text("No Billing History")
                            .font(.speakitHeadline)
                            .foregroundColor(Color.speakitTextPrimary)
                        Text("Your subscription payments and invoices will appear here.")
                            .font(.speakitCaption)
                            .foregroundColor(Color.speakitTextSecondary)
                            .multilineTextAlignment(.center)
                            .padding(.horizontal, 40)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                } else {
                    List {
                        ForEach(items) { item in
                            historyRow(item)
                                .listRowBackground(Color.speakitCardSurface)
                                .listRowSeparatorTint(Color.speakitBorder)
                        }
                    }
                    .listStyle(.insetGrouped)
                    .scrollContentBackground(.hidden)
                }
            }
            .background(Color.speakitScreenBackground.ignoresSafeArea())
            .navigationTitle("Billing History")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") {
                        dismiss()
                    }
                    .foregroundColor(Color.speakitAccentText)
                }
            }
            .task {
                loadHistory()
            }
            .sheet(item: $selectedReceiptItem) { receiptItem in
                PaymentReceiptSheet(item: receiptItem)
                    .presentationDetents([.medium, .large])
                    .presentationDragIndicator(.visible)
            }
        }
        .presentationDetents([.medium, .large], selection: $sheetDetent)
        .presentationDragIndicator(.visible)
    }
    
    @ViewBuilder
    private func historyRow(_ item: PaymentHistoryItem) -> some View {
        Button(action: {
            HapticManager.shared.selection()
            selectedReceiptItem = item
        }) {
            HStack(spacing: 14) {
                ZStack {
                    let circleColor: Color = {
                        if item.isCancellation { return Color.speakitWarning }
                        if item.isDowngrade { return Color.speakitWarning }
                        if item.isUpgrade { return Color.speakitPrimary }
                        return item.isSuccess ? Color.speakitSuccess : (item.isPending ? Color.speakitWarning : Color.speakitError)
                    }()
                    
                    let iconName: String = {
                        if item.isCancellation { return "xmark.circle.fill" }
                        if item.isDowngrade { return "arrow.down.circle.fill" }
                        if item.isUpgrade { return "arrow.up.circle.fill" }
                        return item.isSuccess ? "checkmark" : (item.isPending ? "clock" : "xmark")
                    }()
                    
                    Circle()
                        .fill(circleColor.opacity(0.12))
                        .frame(width: 40, height: 40)
                    
                    Image(systemName: iconName)
                        .font(.speakitSecondary.weight(.bold))
                        .foregroundColor(circleColor)
                }
                
                VStack(alignment: .leading, spacing: 3) {
                    let rowTitle: String = {
                        if item.isCancellation { return "Auto-Renewal Cancelled" }
                        if item.isDowngrade { return "Downgraded to \(item.displayPlanName)" }
                        if item.isUpgrade { return "Upgraded to \(item.displayPlanName)" }
                        return "\(item.displayPlanName) Subscription"
                    }()
                    
                    Text(rowTitle)
                        .font(.speakitSecondary.weight(.semibold))
                        .foregroundColor(Color.speakitTextPrimary)
                    
                    Text(item.formattedDate)
                        .font(.speakitCaptionSmall)
                        .foregroundColor(Color.speakitTextSecondary)
                    
                    if let note = item.invoiceNote, (item.isUpgrade || item.isDowngrade || item.isCancellation) {
                        Text(note)
                            .font(.speakitCaptionSmall)
                            .foregroundColor(Color.speakitTextTertiary)
                            .lineLimit(1)
                            .truncationMode(.tail)
                    } else if item.isAppleStoreKit {
                        HStack(spacing: 3) {
                            Image(systemName: "applelogo")
                                .font(.speakitCaptionSmall)
                            Text("Apple StoreKit • \(item.displayTransactionId)")
                                .font(.speakitMonoBadge)
                                .lineLimit(1)
                        }
                        .foregroundColor(Color.speakitTextTertiary)
                    } else if let orderId = item.razorpayOrderId {
                        Text(orderId)
                            .font(.speakitMonoBadge)
                            .foregroundColor(Color.speakitTextTertiary)
                            .lineLimit(1)
                    }
                }
                
                Spacer()
                
                VStack(alignment: .trailing, spacing: 4) {
                    Text(item.formattedAmount)
                        .font(.speakitSecondary.weight(.bold))
                        .foregroundColor(Color.speakitTextPrimary)
                    
                    HStack(spacing: 4) {
                        let statusText: String = {
                            if item.isCancellation { return "CANCELLED" }
                            if item.isDowngrade { return "DOWNGRADE" }
                            if item.isUpgrade { return "UPGRADED" }
                            return item.status
                        }()
                        
                        let statusColor: Color = {
                            if item.isCancellation { return Color.speakitWarning }
                            if item.isDowngrade { return Color.speakitWarning }
                            if item.isUpgrade { return Color.speakitAccentText }
                            return item.isSuccess ? Color.speakitSuccess : (item.isPending ? Color.speakitWarning : Color.speakitError)
                        }()
                        
                        Text(statusText)
                            .font(.speakitCaptionSmall.weight(.bold))
                            .foregroundColor(statusColor)
                        
                        Image(systemName: "chevron.right")
                            .font(.speakitCaptionSmall.weight(.semibold))
                            .foregroundColor(Color.speakitTextTertiary)
                    }
                }
            }
            .padding(.vertical, 4)
            .frame(minHeight: SpeakITSpacing.minTouchTarget)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
    
    private func loadHistory() {
        isLoading = true
        errorMessage = nil
        Task {
            do {
                let history = try await PaymentService.shared.getPaymentHistory()
                await MainActor.run {
                    self.items = history
                    self.isLoading = false
                }
            } catch {
                await MainActor.run {
                    self.errorMessage = error.userFriendlyMessage
                    self.isLoading = false
                }
            }
        }
    }
}
