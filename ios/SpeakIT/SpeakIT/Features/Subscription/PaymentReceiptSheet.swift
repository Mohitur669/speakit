//
//  PaymentReceiptSheet.swift
//  SpeakIT
//
//  Native Apple-style payment receipt and invoice viewer for subscription transactions with single PDF export.
//

import SwiftUI
import PDFKit

struct PaymentReceiptSheet: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @Environment(AppState.self) private var appState
    
    let item: PaymentHistoryItem
    
    @State private var copiedOrderId: Bool = false
    @State private var pdfURL: URL? = nil
    @State private var showPDFPreview: Bool = false
    
    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 20) {
                    // Header Brand & Status Pill
                    receiptHeader
                    
                    // Main Invoice Card
                    receiptCard
                    
                    // Share / Export PDF Section
                    shareSection
                }
                .padding(.horizontal, SpeakITSpacing.screenMargin)
                .padding(.top, 16)
                .padding(.bottom, 36)
            }
            .background(Color.speakitScreenBackground.ignoresSafeArea())
            .navigationTitle("Payment Receipt")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") {
                        HapticManager.shared.selection()
                        dismiss()
                    }
                    .font(.speakitHeadline)
                    .foregroundColor(Color.speakitAccentText)
                }
            }
            .task {
                if !item.isAppleStoreKit {
                    preparePDF()
                }
            }
            .sheet(isPresented: $showPDFPreview) {
                if let url = pdfURL {
                    NavigationStack {
                        PDFKitView(url: url)
                            .navigationTitle(item.receiptNumber)
                            .navigationBarTitleDisplayMode(.inline)
                            .toolbar {
                                ToolbarItem(placement: .cancellationAction) {
                                    Button("Close") {
                                        showPDFPreview = false
                                    }
                                }
                                ToolbarItem(placement: .confirmationAction) {
                                    ShareLink(
                                        item: url,
                                        preview: SharePreview("SpeakIT Receipt \(item.receiptNumber)", image: Image(systemName: "doc.text.fill"))
                                    ) {
                                        Image(systemName: "square.and.arrow.up")
                                            .font(.speakitHeadline)
                                            .foregroundColor(Color.speakitAccentText)
                                            .frame(minWidth: SpeakITSpacing.minTouchTarget, minHeight: SpeakITSpacing.minTouchTarget)
                                    }
                                    .accessibilityLabel("Share PDF Receipt")
                                }
                            }
                    }
                }
            }
        }
    }
    
    // MARK: - Header
    @ViewBuilder
    private var receiptHeader: some View {
        let statusColor: Color = item.isSuccess ? Color.speakitSuccess : (item.isPending ? Color.speakitWarning : Color.speakitError)
        let statusIcon: String = item.isSuccess ? "checkmark.seal.fill" : (item.isPending ? "clock.fill" : "xmark.seal.fill")
        
        VStack(spacing: 8) {
            ZStack {
                Circle()
                    .fill(statusColor.opacity(0.14))
                    .frame(width: 64, height: 64)
                
                Image(systemName: statusIcon)
                    .font(.speakitTitleLarge)
                    .foregroundColor(statusColor)
            }
            
            Text(item.statusTitle)
                .font(.speakitTitleSection.weight(.bold))
                .foregroundColor(Color.speakitTextPrimary)
            
            Text(item.formattedAmount)
                .font(.speakitTitleLarge.weight(.heavy))
                .foregroundColor(Color.speakitTextPrimary)
            
            Text(item.statusDescription)
                .font(.speakitCaption)
                .foregroundColor(Color.speakitTextSecondary)
        }
        .padding(.vertical, 8)
    }
    
    // MARK: - Receipt Details Card
    @ViewBuilder
    private var receiptCard: some View {
        VStack(spacing: 16) {
            // Receipt Number & Status Banner
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Receipt Number")
                        .font(.speakitCaptionSmall.weight(.bold))
                        .foregroundColor(Color.speakitTextTertiary)
                    Text(item.receiptNumber)
                        .font(.speakitMonoBadge.weight(.bold))
                        .foregroundColor(Color.speakitTextPrimary)
                }
                
                Spacer()
                
                let statusColor: Color = item.isSuccess ? Color.speakitSuccess : (item.isPending ? Color.speakitWarning : Color.speakitError)
                Text(item.status)
                    .font(.speakitCaptionSmall.weight(.bold))
                    .foregroundColor(statusColor)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(statusColor.opacity(0.12))
                    .cornerRadius(8)
            }
            
            Divider()
                .background(Color.speakitBorder)
            
            // Transaction Details Grid
            VStack(spacing: 12) {
                receiptRow(title: "Plan", value: "\(item.displayPlanName) Subscription")
                
                if let name = appState.currentUser?.fullName, !name.isEmpty {
                    receiptRow(title: "Billed To", value: name)
                }
                
                if let email = appState.currentUser?.email, !email.isEmpty {
                    receiptRow(title: "Account Email", value: email)
                }
                
                receiptRow(title: "Billing Cycle", value: "1 Month (Auto-Renewable)")
                
                if let _ = item.razorpayOrderId {
                    let orderTitle = item.isAppleStoreKit ? "Apple Transaction ID" : "Order Reference"
                    let displayId = item.displayTransactionId
                    HStack(alignment: .center) {
                        Text(orderTitle)
                            .font(.speakitCaption)
                            .foregroundColor(Color.speakitTextSecondary)
                        Spacer()
                        Button(action: {
                            UIPasteboard.general.string = displayId
                            HapticManager.shared.success()
                            copiedOrderId = true
                            Task {
                                try? await Task.sleep(for: .seconds(2))
                                await MainActor.run {
                                    copiedOrderId = false
                                }
                            }
                        }) {
                            HStack(spacing: 4) {
                                Text(displayId)
                                    .font(.speakitMonoBadge)
                                    .foregroundColor(Color.speakitTextPrimary)
                                    .lineLimit(1)
                                
                                Image(systemName: copiedOrderId ? "checkmark" : "doc.on.doc")
                                    .font(.speakitCaptionSmall)
                                    .foregroundColor(copiedOrderId ? Color.speakitSuccess : Color.speakitAccentText)
                            }
                            .frame(minHeight: SpeakITSpacing.minTouchTarget)
                        }
                        .accessibilityLabel(copiedOrderId ? "Copied reference" : "Copy \(orderTitle)")
                    }
                }
                
                receiptRow(title: "Payment Method", value: item.displayPaymentMethod)
            }
            
            Divider()
                .background(Color.speakitBorder)
            
            // Line Items Breakdown
            VStack(spacing: 8) {
                HStack {
                    Text("\(item.displayPlanName) Plan Membership")
                        .font(.speakitCaption.weight(.medium))
                        .foregroundColor(Color.speakitTextPrimary)
                    Spacer()
                    Text(item.formattedAmount)
                        .font(.speakitCaption.weight(.semibold))
                        .foregroundColor(Color.speakitTextPrimary)
                }
                
                HStack {
                    Text("Taxes & Fees")
                        .font(.speakitCaption)
                        .foregroundColor(Color.speakitTextSecondary)
                    Spacer()
                    Text("Included")
                        .font(.speakitCaption)
                        .foregroundColor(Color.speakitTextSecondary)
                }
                
                Divider()
                    .background(Color.speakitBorder.opacity(0.5))
                
                HStack {
                    Text(item.isSuccess ? "Total Paid" : (item.isPending ? "Amount Due" : "Amount"))
                        .font(.speakitHeadline)
                        .foregroundColor(Color.speakitTextPrimary)
                    Spacer()
                    Text(item.formattedAmount)
                        .font(.speakitHeadline)
                        .foregroundColor(Color.speakitAccentText)
                }
                .padding(.top, 4)
            }
        }
        .padding(18)
        .background(Color.speakitCardSurface)
        .cornerRadius(18)
        .overlay(
            RoundedRectangle(cornerRadius: 18)
                .stroke(Color.speakitBorder, lineWidth: 1)
        )
    }
    
    // MARK: - Share Section (Single PDF Export or Apple StoreKit Notice)
    @ViewBuilder
    private var shareSection: some View {
        if item.isAppleStoreKit {
            VStack(alignment: .leading, spacing: 14) {
                HStack(alignment: .top, spacing: 12) {
                    Image(systemName: "applelogo")
                        .font(.speakitTitleSection)
                        .foregroundColor(Color.speakitTextPrimary)
                    
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Apple In-App Purchase")
                            .font(.speakitSecondary.weight(.semibold))
                            .foregroundColor(Color.speakitTextPrimary)
                        
                        Text(item.invoiceNote ?? "Invoices for App Store purchases are sent to your Apple ID email. You can view your purchase history in your Apple account settings.")
                            .font(.speakitCaption)
                            .foregroundColor(Color.speakitTextSecondary)
                            .lineSpacing(2)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
                .padding(16)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(Color.speakitCardSurface)
                .cornerRadius(14)
                .overlay(
                    RoundedRectangle(cornerRadius: 14)
                        .stroke(Color.speakitBorder, lineWidth: 1)
                )
                
                Button(action: {
                    HapticManager.shared.selection()
                    if let url = URL(string: "https://apps.apple.com/account/subscriptions") {
                        openURL(url)
                    }
                }) {
                    HStack(spacing: 8) {
                        Image(systemName: "arrow.up.forward.app.fill")
                            .font(.speakitSecondary.weight(.semibold))
                        Text("Manage in Apple Account")
                            .font(.speakitSecondary.weight(.semibold))
                    }
                    .foregroundColor(Color.speakitAccentText)
                    .frame(maxWidth: .infinity)
                    .frame(minHeight: SpeakITSpacing.buttonHeight)
                    .background(Color.speakitPrimary.opacity(0.1))
                    .cornerRadius(12)
                }
            }
        } else {
            VStack(spacing: 12) {
                if let url = pdfURL {
                    ShareLink(
                        item: url,
                        preview: SharePreview("SpeakIT Receipt \(item.receiptNumber)", image: Image(systemName: "doc.text.fill"))
                    ) {
                        HStack(spacing: 8) {
                            Image(systemName: "arrow.down.doc.fill")
                                .font(.speakitHeadline)
                            Text("Export PDF Receipt")
                                .font(.speakitHeadline)
                        }
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .frame(minHeight: SpeakITSpacing.buttonHeight)
                        .background(Color.speakitPrimary)
                        .cornerRadius(SpeakITSpacing.buttonRadius)
                    }
                    
                    Button(action: {
                        HapticManager.shared.selection()
                        showPDFPreview = true
                    }) {
                        HStack(spacing: 6) {
                            Image(systemName: "eye.fill")
                                .font(.speakitCaption.weight(.semibold))
                            Text("Preview PDF Document")
                                .font(.speakitSecondary.weight(.semibold))
                        }
                        .foregroundColor(Color.speakitAccentText)
                        .frame(maxWidth: .infinity)
                        .frame(minHeight: SpeakITSpacing.minTouchTarget)
                        .background(Color.speakitBadgeBackground)
                        .cornerRadius(SpeakITSpacing.buttonRadius)
                    }
                } else {
                    ProgressView("Generating PDF...")
                        .frame(maxWidth: .infinity)
                        .frame(minHeight: SpeakITSpacing.buttonHeight)
                }
                
                Text("Exports a single, official vector PDF invoice document matching your transaction details.")
                    .font(.speakitCaptionSmall)
                    .foregroundColor(Color.speakitTextTertiary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 16)
            }
        }
    }
    
    @ViewBuilder
    private func receiptRow(title: String, value: String) -> some View {
        HStack {
            Text(title)
                .font(.speakitCaption)
                .foregroundColor(Color.speakitTextSecondary)
            Spacer()
            Text(value)
                .font(.speakitCaption.weight(.medium))
                .foregroundColor(Color.speakitTextPrimary)
        }
    }
    
    private func preparePDF() {
        if pdfURL == nil {
            pdfURL = PaymentReceiptPDFGenerator.generatePDF(item: item, user: appState.currentUser)
        }
    }
}

// MARK: - In-App PDF Viewer
struct PDFKitView: UIViewRepresentable {
    let url: URL
    
    func makeUIView(context: Context) -> PDFView {
        let pdfView = PDFView()
        pdfView.document = PDFDocument(url: url)
        pdfView.autoScales = true
        pdfView.displayMode = .singlePageContinuous
        pdfView.backgroundColor = UIColor.systemGroupedBackground
        return pdfView
    }
    
    func updateUIView(_ uiView: PDFView, context: Context) {
        if uiView.document?.documentURL != url {
            uiView.document = PDFDocument(url: url)
        }
    }
}
