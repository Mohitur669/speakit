package com.speakit.billing.service;

import com.speakit.billing.entity.Payment;
import com.speakit.billing.entity.PaymentStatus;
import com.speakit.billing.entity.PlanType;
import com.speakit.user.entity.User;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Generates branded, detailed A4 PDF payment receipts using Apache PDFBox.
 */
@Service
public class PaymentReceiptPdfService {

    private static final Color BRAND_COBALT = new Color(15, 82, 186);      // #0F52BA
    private static final Color BRAND_COBALT_DARK = new Color(11, 61, 140); // #0B3D8C
    private static final Color INK_PRIMARY = new Color(17, 19, 24);        // #111318
    private static final Color INK_MUTED = new Color(85, 91, 102);         // #555B66
    private static final Color SURFACE_CARD = new Color(248, 250, 252);    // #F8FAFC
    private static final Color BORDER_LIGHT = new Color(220, 224, 230);    // #DCE0E6
    private static final Color SUCCESS_BG = new Color(236, 253, 245);
    private static final Color SUCCESS_TEXT = new Color(4, 120, 87);
    private static final Color DANGER_BG = new Color(254, 242, 242);
    private static final Color DANGER_TEXT = new Color(185, 28, 28);
    private static final Color NEUTRAL_BG = new Color(241, 245, 249);
    private static final Color WHITE = Color.WHITE;

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    public byte[] generateReceiptPdf(Payment payment, User user) throws IOException {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            PDType1Font fontBold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDType1Font fontRegular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDType1Font fontMono = new PDType1Font(Standard14Fonts.FontName.COURIER);

            float pageWidth = page.getMediaBox().getWidth();
            float pageHeight = page.getMediaBox().getHeight();
            float margin = 44f;
            float contentWidth = pageWidth - (margin * 2);

            String receiptNumber = resolveReceiptNumber(payment);
            String issuedDate = formatDate(payment.getCreatedAt());
            String customerName = (user.getFullName() != null && !user.getFullName().isBlank())
                    ? user.getFullName()
                    : user.getUsername();
            String customerEmail = user.getEmail() != null ? user.getEmail() : "N/A";
            String planName = resolvePlanName(payment);
            String paymentType = resolvePaymentType(payment);
            String method = resolvePaymentMethod(payment);
            String provider = resolveProvider(payment);
            String txRef = resolveTransactionRef(payment);
            String currency = payment.getCurrency() != null ? payment.getCurrency() : "INR";
            BigDecimal totalAmount = payment.getAmount() != null ? payment.getAmount() : BigDecimal.ZERO;
            BigDecimal taxAmount = payment.getTaxAmount() != null ? payment.getTaxAmount() : BigDecimal.ZERO;
            BigDecimal subtotal = totalAmount.subtract(taxAmount).max(BigDecimal.ZERO);
            String statusText = payment.getStatus() != null ? payment.getStatus().name() : "UNKNOWN";

            try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
                // 1. Top Brand Header Banner
                float headerHeight = 104f;
                float headerY = pageHeight - headerHeight;
                fillRect(cs, 0, headerY, pageWidth, headerHeight, BRAND_COBALT);
                fillRect(cs, 0, headerY, pageWidth, 4f, BRAND_COBALT_DARK);

                // Brand wordmark & subtitle
                drawText(cs, fontBold, 22f, WHITE, margin, pageHeight - 44f, "SpeakIT");
                drawText(cs, fontRegular, 10f, new Color(219, 234, 254), margin, pageHeight - 62f,
                        "AI Voice Synthesis & Speech Intelligence");
                drawText(cs, fontRegular, 9.5f, new Color(191, 219, 254), margin, pageHeight - 78f,
                        "speakit.mohitur.com");

                // Right side of header: Document title & receipt number
                drawRightText(cs, fontBold, 14f, WHITE, pageWidth - margin, pageHeight - 42f,
                        "PAYMENT RECEIPT");
                drawRightText(cs, fontRegular, 10f, new Color(219, 234, 254), pageWidth - margin, pageHeight - 60f,
                        "Receipt #: " + receiptNumber);
                drawRightText(cs, fontRegular, 9.5f, new Color(219, 234, 254), pageWidth - margin, pageHeight - 76f,
                        "Issued: " + issuedDate);

                // 2. Status & Summary Strip
                float y = headerY - 26f;
                float stripHeight = 46f;
                fillRoundedBox(cs, margin, y - stripHeight, contentWidth, stripHeight, SURFACE_CARD, BORDER_LIGHT);

                drawText(cs, fontRegular, 9f, INK_MUTED, margin + 16f, y - 18f, "PAYMENT STATUS");
                drawStatusPill(cs, fontBold, margin + 16f, y - 37f, statusText, payment.getStatus());

                drawText(cs, fontRegular, 9f, INK_MUTED, margin + 190f, y - 18f, "TRANSACTION TYPE");
                drawText(cs, fontBold, 11f, INK_PRIMARY, margin + 190f, y - 35f, paymentType);

                drawRightText(cs, fontRegular, 9f, INK_MUTED, pageWidth - margin - 16f, y - 18f, "AMOUNT PAID");
                drawRightText(cs, fontBold, 14f, BRAND_COBALT, pageWidth - margin - 16f, y - 36f,
                        currency + " " + formatAmount(totalAmount));

                // 3. Billed To & Merchant Details (2 Columns)
                y -= (stripHeight + 22f);
                float colGap = 16f;
                float colWidth = (contentWidth - colGap) / 2f;
                float infoBoxHeight = 96f;

                fillRoundedBox(cs, margin, y - infoBoxHeight, colWidth, infoBoxHeight, WHITE, BORDER_LIGHT);
                drawText(cs, fontBold, 9.5f, BRAND_COBALT, margin + 14f, y - 18f, "BILLED TO");
                drawLine(cs, margin + 14f, y - 25f, margin + colWidth - 14f, y - 25f, BORDER_LIGHT);
                drawText(cs, fontBold, 11f, INK_PRIMARY, margin + 14f, y - 43f, truncate(customerName, 34));
                drawText(cs, fontRegular, 9.5f, INK_MUTED, margin + 14f, y - 60f, "Email: " + truncate(customerEmail, 34));
                drawText(cs, fontRegular, 9.5f, INK_MUTED, margin + 14f, y - 76f, "Account: @" + truncate(user.getUsername(), 30));

                float rightColX = margin + colWidth + colGap;
                fillRoundedBox(cs, rightColX, y - infoBoxHeight, colWidth, infoBoxHeight, WHITE, BORDER_LIGHT);
                drawText(cs, fontBold, 9.5f, BRAND_COBALT, rightColX + 14f, y - 18f, "ISSUED BY");
                drawLine(cs, rightColX + 14f, y - 25f, rightColX + colWidth - 14f, y - 25f, BORDER_LIGHT);
                drawText(cs, fontBold, 11f, INK_PRIMARY, rightColX + 14f, y - 43f, "SpeakIT Platform");
                drawText(cs, fontRegular, 9.5f, INK_MUTED, rightColX + 14f, y - 60f, "Web: https://speakit.mohitur.com");
                drawText(cs, fontRegular, 9.5f, INK_MUTED, rightColX + 14f, y - 76f, "Support: support@speakit.mohitur.com");

                // 4. Itemized Billing Breakdown Table
                y -= (infoBoxHeight + 26f);
                drawText(cs, fontBold, 11f, INK_PRIMARY, margin, y, "Billing Summary");
                y -= 10f;

                float tableHeaderH = 28f;
                fillRect(cs, margin, y - tableHeaderH, contentWidth, tableHeaderH, SURFACE_CARD);
                drawLine(cs, margin, y, pageWidth - margin, y, BORDER_LIGHT);
                drawLine(cs, margin, y - tableHeaderH, pageWidth - margin, y - tableHeaderH, BORDER_LIGHT);

                drawText(cs, fontBold, 9f, INK_MUTED, margin + 14f, y - 18f, "DESCRIPTION");
                drawText(cs, fontBold, 9f, INK_MUTED, margin + 285f, y - 18f, "BILLING CYCLE");
                drawRightText(cs, fontBold, 9f, INK_MUTED, pageWidth - margin - 14f, y - 18f, "AMOUNT");

                y -= tableHeaderH;
                float rowH = 38f;
                drawLine(cs, margin, y - rowH, pageWidth - margin, y - rowH, BORDER_LIGHT);
                drawText(cs, fontBold, 10.5f, INK_PRIMARY, margin + 14f, y - 18f,
                        "SpeakIT " + planName + " Plan (" + paymentType + ")");
                drawText(cs, fontRegular, 9f, INK_MUTED, margin + 14f, y - 31f,
                        "Digital voice synthesis & speech intelligence subscription");
                drawText(cs, fontRegular, 10f, INK_PRIMARY, margin + 285f, y - 22f, "Monthly");
                drawRightText(cs, fontBold, 10.5f, INK_PRIMARY, pageWidth - margin - 14f, y - 22f,
                        currency + " " + formatAmount(subtotal));

                y -= rowH;

                // Subtotal, Tax, Total rows
                float summaryRowH = 26f;
                drawText(cs, fontRegular, 9.5f, INK_MUTED, margin + 285f, y - 17f, "Subtotal");
                drawRightText(cs, fontRegular, 9.5f, INK_PRIMARY, pageWidth - margin - 14f, y - 17f,
                        currency + " " + formatAmount(subtotal));
                y -= summaryRowH;

                drawText(cs, fontRegular, 9.5f, INK_MUTED, margin + 285f, y - 17f, "Taxes & Fees");
                drawRightText(cs, fontRegular, 9.5f, INK_PRIMARY, pageWidth - margin - 14f, y - 17f,
                        currency + " " + formatAmount(taxAmount));
                y -= summaryRowH;

                fillRect(cs, margin + 265f, y - 30f, contentWidth - 265f, 30f, SURFACE_CARD);
                drawLine(cs, margin + 265f, y, pageWidth - margin, y, BORDER_LIGHT);
                drawLine(cs, margin + 265f, y - 30f, pageWidth - margin, y - 30f, BRAND_COBALT);
                drawText(cs, fontBold, 10.5f, INK_PRIMARY, margin + 285f, y - 19f, "Total Paid");
                drawRightText(cs, fontBold, 11.5f, BRAND_COBALT, pageWidth - margin - 14f, y - 19f,
                        currency + " " + formatAmount(totalAmount));

                // 5. Transaction & Payment Metadata
                y -= 60f;
                drawText(cs, fontBold, 11f, INK_PRIMARY, margin, y, "Transaction Details");
                y -= 10f;

                String[][] metaRows = new String[][]{
                        {"Payment Provider", provider},
                        {"Payment Method", method},
                        {"Order ID", safe(payment.getRazorpayOrderId())},
                        {"Transaction Reference", txRef},
                        {"Currency", currency},
                        {"Timestamp", issuedDate}
                };

                float metaRowH = 26f;
                for (int i = 0; i < metaRows.length; i++) {
                    float rowTop = y - (i * metaRowH);
                    if (i % 2 == 0) {
                        fillRect(cs, margin, rowTop - metaRowH, contentWidth, metaRowH, SURFACE_CARD);
                    }
                    drawLine(cs, margin, rowTop - metaRowH, pageWidth - margin, rowTop - metaRowH, BORDER_LIGHT);
                    drawText(cs, fontRegular, 9.5f, INK_MUTED, margin + 14f, rowTop - 17f, metaRows[i][0]);
                    drawRightText(cs, fontRegular, 9.5f, INK_PRIMARY, pageWidth - margin - 14f, rowTop - 17f,
                            truncate(metaRows[i][1], 48));
                }

                // Optional notes (word-wrapped so full text is never truncated)
                float afterMetaY = y - (metaRows.length * metaRowH) - 18f;
                if (payment.getNotes() != null && !payment.getNotes().isBlank()) {
                    drawText(cs, fontBold, 9.5f, INK_MUTED, margin, afterMetaY, "Notes:");
                    float notesMaxWidth = contentWidth - 44f;
                    java.util.List<String> wrappedLines = wrapText(payment.getNotes(), fontRegular, 9.5f, notesMaxWidth);
                    for (int i = 0; i < wrappedLines.size() && (afterMetaY - (i * 13f)) > 90f; i++) {
                        drawText(cs, fontRegular, 9.5f, INK_PRIMARY, margin + 44f, afterMetaY - (i * 13f),
                                wrappedLines.get(i));
                    }
                }

                // 6. Footer
                float footerY = 58f;
                drawLine(cs, margin, footerY + 18f, pageWidth - margin, footerY + 18f, BORDER_LIGHT);
                drawText(cs, fontRegular, 8.5f, INK_MUTED, margin, footerY,
                        "This is a computer-generated official payment receipt from SpeakIT. No physical signature is required.");
                drawText(cs, fontRegular, 8.5f, INK_MUTED, margin, footerY - 14f,
                        "For billing inquiries, contact support@speakit.mohitur.com with Receipt # " + receiptNumber + ".");
                drawRightText(cs, fontBold, 8.5f, BRAND_COBALT, pageWidth - margin, footerY - 14f,
                        "speakit.mohitur.com");
            }

            document.save(out);
            return out.toByteArray();
        }
    }

    private String resolveReceiptNumber(Payment payment) {
        if (payment.getInvoiceNumber() != null && !payment.getInvoiceNumber().isBlank()) {
            return payment.getInvoiceNumber();
        }
        return "RCPT-" + (payment.getId() != null ? String.format("%06d", payment.getId()) : "000000");
    }

    private String resolvePlanName(Payment payment) {
        PlanType resolved = payment.getPlanType();
        if (resolved == null && payment.getSubscription() != null) {
            resolved = payment.getSubscription().getPlanType();
        }
        if (resolved == null) return "Standard";
        return switch (resolved) {
            case PRO -> "Pro";
            case PRO_PLUS -> "Pro Plus";
            case ENTERPRISE -> "Enterprise";
            case FREE -> "Free";
        };
    }

    private String resolvePaymentType(Payment payment) {
        if ((payment.getAmount() != null && payment.getAmount().compareTo(BigDecimal.ZERO) == 0)
                || (payment.getStatus() != null && "DOWNGRADED".equalsIgnoreCase(payment.getStatus().name()))) {
            return "Downgrade";
        }
        if (payment.getNotes() != null && payment.getNotes().toLowerCase().contains("renewal")) {
            return "Renewal";
        }
        return "Upgrade";
    }

    private String resolveProvider(Payment payment) {
        if ("APPLE_STOREKIT".equalsIgnoreCase(payment.getPaymentProvider())
                || (payment.getRazorpayOrderId() != null && payment.getRazorpayOrderId().startsWith("apple_"))) {
            return "Apple StoreKit 2";
        }
        return "Razorpay";
    }

    private String resolvePaymentMethod(Payment payment) {
        if ("APPLE_STOREKIT".equalsIgnoreCase(payment.getPaymentProvider())
                || (payment.getRazorpayOrderId() != null && payment.getRazorpayOrderId().startsWith("apple_"))) {
            return "In-App Purchase (iOS)";
        }
        return payment.getPaymentMethod() != null && !payment.getPaymentMethod().isBlank()
                ? payment.getPaymentMethod()
                : "Razorpay Gateway";
    }

    private String resolveTransactionRef(Payment payment) {
        if (payment.getRazorpayPaymentId() != null && !payment.getRazorpayPaymentId().isBlank()) {
            return payment.getRazorpayPaymentId();
        }
        return safe(payment.getRazorpayOrderId());
    }

    private String formatDate(LocalDateTime dt) {
        return dt != null ? DATE_FORMATTER.format(dt) : DATE_FORMATTER.format(LocalDateTime.now());
    }

    private String formatAmount(BigDecimal value) {
        if (value == null) return "0.00";
        return String.format("%,.2f", value);
    }

    private String safe(String val) {
        return val != null && !val.isBlank() ? val : "N/A";
    }

    private String truncate(String val, int maxLen) {
        if (val == null) return "N/A";
        String clean = val.replace("\r", " ").replace("\n", " ").trim();
        return clean.length() <= maxLen ? clean : clean.substring(0, maxLen - 3) + "...";
    }

    private void drawStatusPill(
            PDPageContentStream cs,
            PDType1Font fontBold,
            float x,
            float y,
            String statusText,
            PaymentStatus status) throws IOException {
        Color bg = NEUTRAL_BG;
        Color fg = INK_PRIMARY;
        if (status == PaymentStatus.SUCCESS) {
            bg = SUCCESS_BG;
            fg = SUCCESS_TEXT;
        } else if (status == PaymentStatus.FAILED) {
            bg = DANGER_BG;
            fg = DANGER_TEXT;
        }
        float pillW = Math.max(66f, (statusText.length() * 6.5f) + 18f);
        float pillH = 17f;
        fillRect(cs, x, y - 4f, pillW, pillH, bg);
        drawText(cs, fontBold, 9f, fg, x + 9f, y + 1f, statusText);
    }

    private void fillRect(PDPageContentStream cs, float x, float y, float w, float h, Color color) throws IOException {
        cs.setNonStrokingColor(color);
        cs.addRect(x, y, w, h);
        cs.fill();
    }

    private void fillRoundedBox(
            PDPageContentStream cs,
            float x,
            float y,
            float w,
            float h,
            Color fill,
            Color border) throws IOException {
        cs.setNonStrokingColor(fill);
        cs.addRect(x, y, w, h);
        cs.fill();
        cs.setStrokingColor(border);
        cs.setLineWidth(0.8f);
        cs.addRect(x, y, w, h);
        cs.stroke();
    }

    private void drawLine(PDPageContentStream cs, float x1, float y1, float x2, float y2, Color color) throws IOException {
        cs.setStrokingColor(color);
        cs.setLineWidth(0.75f);
        cs.moveTo(x1, y1);
        cs.lineTo(x2, y2);
        cs.stroke();
    }

    private void drawText(
            PDPageContentStream cs,
            PDType1Font font,
            float size,
            Color color,
            float x,
            float y,
            String text) throws IOException {
        cs.beginText();
        cs.setFont(font, size);
        cs.setNonStrokingColor(color);
        cs.newLineAtOffset(x, y);
        cs.showText(sanitizeAscii(text));
        cs.endText();
    }

    private void drawRightText(
            PDPageContentStream cs,
            PDType1Font font,
            float size,
            Color color,
            float rightX,
            float y,
            String text) throws IOException {
        String safeText = sanitizeAscii(text);
        float textWidth = (font.getStringWidth(safeText) / 1000f) * size;
        drawText(cs, font, size, color, rightX - textWidth, y, safeText);
    }

    private java.util.List<String> wrapText(String text, PDType1Font font, float fontSize, float maxWidth) throws IOException {
        java.util.List<String> lines = new java.util.ArrayList<>();
        String clean = sanitizeAscii(text).replace("\r", " ").replace("\n", " ").trim();
        if (clean.isEmpty()) return lines;
        String[] words = clean.split("\\s+");
        StringBuilder current = new StringBuilder();
        for (String word : words) {
            String candidate = current.isEmpty() ? word : current + " " + word;
            float w = (font.getStringWidth(candidate) / 1000f) * fontSize;
            if (w <= maxWidth) {
                current.setLength(0);
                current.append(candidate);
            } else {
                if (!current.isEmpty()) {
                    lines.add(current.toString());
                }
                current.setLength(0);
                current.append(word);
            }
        }
        if (!current.isEmpty()) {
            lines.add(current.toString());
        }
        return lines;
    }

    private String sanitizeAscii(String text) {
        if (text == null) return "";
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 32 && c <= 126) {
                sb.append(c);
            } else {
                sb.append(' ');
            }
        }
        return sb.toString();
    }
}
