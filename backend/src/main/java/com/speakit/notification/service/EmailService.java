package com.speakit.notification.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.ses.model.Body;
import software.amazon.awssdk.services.ses.model.Content;
import software.amazon.awssdk.services.ses.model.Destination;
import software.amazon.awssdk.services.ses.model.Message;
import software.amazon.awssdk.services.ses.model.RawMessage;
import software.amazon.awssdk.services.ses.model.SendEmailRequest;
import software.amazon.awssdk.services.ses.model.SendRawEmailRequest;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Enterprise Production-Grade Email Service for transactional email delivery.
 * Supports HTML templating, custom From/Reply-To headers, and asynchronous
 * execution.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${app.mail.from:noreply@example.com}")
    private String fromEmail;

    @Value("${app.mail.reply-to:support@example.com}")
    private String replyToEmail;

    @Value("${app.email.provider:RESEND}")
    private String emailProvider;

    @Value("${resend.api-key:}")
    private String resendApiKey;

    @Value("${resend.from-address:}")
    private String resendFromEmail;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${aws.ses.accessKeyId:}")
    private String sesAccessKey;

    @Value("${aws.ses.secretKey:}")
    private String sesSecretKey;

    @Value("${aws.ses.region:}")
    private String sesRegion;

    @Value("${aws.accessKeyId:}")
    private String defaultAccessKey;

    @Value("${aws.secretKey:}")
    private String defaultSecretKey;

    @Value("${aws.region:ap-south-1}")
    private String defaultRegion;

    private SesClient sesClient;

    @PostConstruct
    public void init() {
        if ("SES_API".equalsIgnoreCase(emailProvider)) {
            String activeAccessKey = (sesAccessKey != null && !sesAccessKey.isBlank()) ? sesAccessKey
                    : defaultAccessKey;
            String activeSecretKey = (sesSecretKey != null && !sesSecretKey.isBlank()) ? sesSecretKey
                    : defaultSecretKey;
            String activeRegion = (sesRegion != null && !sesRegion.isBlank()) ? sesRegion : defaultRegion;

            if (activeAccessKey != null && !activeAccessKey.isBlank() && activeSecretKey != null
                    && !activeSecretKey.isBlank()) {
                this.sesClient = SesClient.builder()
                        .region(Region.of(activeRegion))
                        .credentialsProvider(StaticCredentialsProvider.create(
                                AwsBasicCredentials.create(activeAccessKey, activeSecretKey)))
                        .build();
                log.info("Initialized AWS SES API Client with active credentials for region: {}", activeRegion);
            } else {
                log.warn("AWS SES API selected but AWS credentials are empty. Email service will fallback to SMTP.");
            }
        }
    }

    /**
     * General purpose email sending method with TLS.
     */
    @Async
    public void sendEmail(String to, String subject, String htmlContent) {
        if (shouldUseResend()) {
            sendViaResendApi(to, subject, htmlContent, null, null);
            return;
        }
        if ("SES_API".equalsIgnoreCase(emailProvider) && sesClient != null) {
            try {
                SendEmailRequest emailRequest = SendEmailRequest.builder()
                        .destination(Destination.builder().toAddresses(to).build())
                        .message(Message.builder()
                                .subject(Content.builder().data(subject).charset("UTF-8").build())
                                .body(Body.builder()
                                        .html(Content.builder().data(htmlContent).charset("UTF-8").build())
                                        .build())
                                .build())
                        .source(fromEmail)
                        .replyToAddresses(replyToEmail)
                        .build();

                sesClient.sendEmail(emailRequest);
                log.info("Successfully sent transactional email via AWS SES API to: {} with subject: {}", to, subject);
            } catch (Exception e) {
                log.error("Failed to send transactional email via AWS SES API to: {} with subject: {}. Error: {}", to,
                        subject,
                        e.getMessage(), e);
            }
        } else {
            try {
                MimeMessage message = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(
                        message,
                        MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                        StandardCharsets.UTF_8.name());

                helper.setFrom(fromEmail);
                helper.setReplyTo(replyToEmail);
                helper.setTo(to);
                helper.setSubject(subject);
                helper.setText(htmlContent, true);

                mailSender.send(message);
                log.info("Successfully sent transactional email via SMTP to: {} with subject: {}", to, subject);
            } catch (Exception e) {
                log.error("Failed to send transactional email via SMTP to: {} with subject: {}. Error: {}", to, subject,
                        e.getMessage(), e);
            }
        }
    }

    /**
     * Sends a transactional HTML email with a binary attachment (e.g., PDF receipt) via SES raw email or SMTP.
     */
    @Async
    public void sendEmailWithAttachment(
            String to,
            String subject,
            String htmlContent,
            byte[] attachmentBytes,
            String attachmentFilename,
            String contentType) {
        if (attachmentBytes == null || attachmentBytes.length == 0) {
            sendEmail(to, subject, htmlContent);
            return;
        }
        String resolvedFilename = attachmentFilename != null && !attachmentFilename.isBlank()
                ? attachmentFilename
                : "receipt.pdf";
        if (shouldUseResend()) {
            sendViaResendApi(to, subject, htmlContent, attachmentBytes, resolvedFilename);
            return;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    message,
                    MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                    StandardCharsets.UTF_8.name());

            helper.setFrom(fromEmail);
            helper.setReplyTo(replyToEmail);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlContent, true);
            helper.addAttachment(
                    resolvedFilename,
                    new ByteArrayResource(attachmentBytes),
                    contentType != null ? contentType : "application/pdf");

            if ("SES_API".equalsIgnoreCase(emailProvider) && sesClient != null) {
                ByteArrayOutputStream rawOut = new ByteArrayOutputStream();
                message.writeTo(rawOut);
                SendRawEmailRequest rawRequest = SendRawEmailRequest.builder()
                        .rawMessage(RawMessage.builder()
                                .data(SdkBytes.fromByteArray(rawOut.toByteArray()))
                                .build())
                        .build();
                sesClient.sendRawEmail(rawRequest);
                log.info("Successfully sent email with attachment via AWS SES API to: {} with subject: {}", to, subject);
            } else {
                mailSender.send(message);
                log.info("Successfully sent email with attachment via SMTP to: {} with subject: {}", to, subject);
            }
        } catch (Exception e) {
            log.error("Failed to send email with attachment to: {} with subject: {}. Error: {}", to, subject,
                    e.getMessage(), e);
        }
    }

    /**
     * Sends One-Time Password (OTP) for authentication or critical operations.
     */
    public void sendOtpEmail(String to, String username, String otpCode, int expiryMinutes) {
        String subject = "Your SpeakIT OTP Verification Code";
        String content = String.format(
                "<html>" +
                        "<body style='font-family: Arial, sans-serif; line-height: 1.6; color: #333; max-width: 600px; margin: 0 auto; padding: 20px;'>"
                        +
                        "  <div style='background-color: #4F46E5; padding: 20px; text-align: center; border-radius: 8px 8px 0 0;'>"
                        +
                        "    <h1 style='color: white; margin: 0; font-size: 24px;'>SpeakIT</h1>" +
                        "  </div>" +
                        "  <div style='border: 1px solid #e5e7eb; border-top: none; padding: 20px; border-radius: 0 0 8px 8px;'>"
                        +
                        "    <p>Hello <strong>%s</strong>,</p>" +
                        "    <p>You requested a verification code to access your SpeakIT account. Use the OTP code below to verify your identity:</p>"
                        +
                        "    <div style='text-align: center; margin: 30px 0;'>" +
                        "      <span style='background-color: #f3f4f6; border: 1px dashed #4F46E5; color: #4F46E5; font-size: 32px; font-weight: bold; letter-spacing: 5px; padding: 12px 30px; border-radius: 6px; display: inline-block;'>%s</span>"
                        +
                        "    </div>" +
                        "    <p style='color: #6b7280; font-size: 14px;'>This code is highly sensitive and will expire in <strong>%d minutes</strong>. If you did not initiate this request, please change your password immediately or contact security.</p>"
                        +
                        "    <hr style='border: none; border-top: 1px solid #e5e7eb; margin: 20px 0;' />" +
                        "    <p style='font-size: 12px; color: #9ca3af;'>This is an automated security message. Please do not reply directly to this email.</p>"
                        +
                        "  </div>" +
                        "</body>" +
                        "</html>",
                username, otpCode, expiryMinutes);
        sendEmail(to, subject, content);
    }

    /**
     * Sends Verification Link for account onboarding activation.
     */
    public void sendVerificationEmail(String to, String username, String verificationUrl) {
        String subject = "Verify your SpeakIT Account";
        String content = String.format(
                "<html>" +
                        "<body style='font-family: Arial, sans-serif; line-height: 1.6; color: #333; max-width: 600px; margin: 0 auto; padding: 20px;'>"
                        +
                        "  <div style='background-color: #4F46E5; padding: 20px; text-align: center; border-radius: 8px 8px 0 0;'>"
                        +
                        "    <h1 style='color: white; margin: 0; font-size: 24px;'>Welcome to SpeakIT</h1>" +
                        "  </div>" +
                        "  <div style='border: 1px solid #e5e7eb; border-top: none; padding: 20px; border-radius: 0 0 8px 8px;'>"
                        +
                        "    <p>Hello <strong>%s</strong>,</p>" +
                        "    <p>Thank you for signing up for SpeakIT! To activate your account and start generating high-quality speech, click the button below to verify your email address:</p>"
                        +
                        "    <div style='text-align: center; margin: 35px 0;'>" +
                        "      <a href='%s' style='background-color: #4F46E5; color: white; padding: 12px 30px; font-weight: bold; text-decoration: none; border-radius: 6px; display: inline-block;'>Verify Email Address</a>"
                        +
                        "    </div>" +
                        "    <p>Or copy and paste this URL into your browser:</p>" +
                        "    <p style='word-break: break-all; font-size: 14px; color: #4F46E5;'><a href='%s'>%s</a></p>"
                        +
                        "    <hr style='border: none; border-top: 1px solid #e5e7eb; margin: 20px 0;' />" +
                        "    <p style='font-size: 12px; color: #9ca3af;'>If you didn't create a SpeakIT account, you can safely ignore this email.</p>"
                        +
                        "  </div>" +
                        "</body>" +
                        "</html>",
                username, verificationUrl, verificationUrl, verificationUrl);
        sendEmail(to, subject, content);
    }

    /**
     * Sends Password Reset link for account security restoration.
     */
    public void sendPasswordResetEmail(String to, String username, String resetUrl) {
        String subject = "Reset your SpeakIT Password";
        String content = String.format(
                "<html>" +
                        "<body style='font-family: Arial, sans-serif; line-height: 1.6; color: #333; max-width: 600px; margin: 0 auto; padding: 20px;'>"
                        +
                        "  <div style='background-color: #ef4444; padding: 20px; text-align: center; border-radius: 8px 8px 0 0;'>"
                        +
                        "    <h1 style='color: white; margin: 0; font-size: 24px;'>SpeakIT Password Reset</h1>" +
                        "  </div>" +
                        "  <div style='border: 1px solid #e5e7eb; border-top: none; padding: 20px; border-radius: 0 0 8px 8px;'>"
                        +
                        "    <p>Hello <strong>%s</strong>,</p>" +
                        "    <p>We received a request to reset the password for your SpeakIT account. Click the button below to set a new password:</p>"
                        +
                        "    <div style='text-align: center; margin: 35px 0;'>" +
                        "      <a href='%s' style='background-color: #ef4444; color: white; padding: 12px 30px; font-weight: bold; text-decoration: none; border-radius: 6px; display: inline-block;'>Reset Password</a>"
                        +
                        "    </div>" +
                        "    <p>Or copy and paste this URL into your browser:</p>" +
                        "    <p style='word-break: break-all; font-size: 14px; color: #ef4444;'><a href='%s'>%s</a></p>"
                        +
                        "    <p style='color: #6b7280; font-size: 14px;'>This link is valid for 24 hours. If you did not request a password reset, please ignore this email; your account is secure.</p>"
                        +
                        "    <hr style='border: none; border-top: 1px solid #e5e7eb; margin: 20px 0;' />" +
                        "    <p style='font-size: 12px; color: #9ca3af;'>For security reasons, do not forward this email to anyone.</p>"
                        +
                        "  </div>" +
                        "</body>" +
                        "</html>",
                username, resetUrl, resetUrl, resetUrl);
        sendEmail(to, subject, content);
    }

    /**
     * Sends Account Deletion confirmation message in compliance with DPDP Act and App Store guidelines.
     */
    public void sendAccountDeletionEmail(String to, String username) {
        String subject = "Your SpeakIT Account Has Been Permanently Deleted";
        String content = String.format(
                "<html>" +
                        "<body style='font-family: Arial, sans-serif; line-height: 1.6; color: #333; max-width: 600px; margin: 0 auto; padding: 20px;'>" +
                        "  <div style='background-color: #ef4444; padding: 20px; text-align: center; border-radius: 8px 8px 0 0;'>" +
                        "    <h1 style='color: white; margin: 0; font-size: 22px;'>Account Deletion Complete</h1>" +
                        "  </div>" +
                        "  <div style='border: 1px solid #e5e7eb; border-top: none; padding: 20px; border-radius: 0 0 8px 8px;'>" +
                        "    <p>Hello <strong>%s</strong>,</p>" +
                        "    <p>Your SpeakIT account and associated personal data (voice synthesis history, transcriptions, audio files, and avatar) have been permanently deleted in accordance with your request and the Digital Personal Data Protection (DPDP) Act.</p>" +
                        "    <p>All active sessions and tokens have been revoked with immediate effect. Any statutory billing transaction records have been detached and anonymized per accounting regulations.</p>" +
                        "    <p>We are sorry to see you go. If you ever wish to use SpeakIT again, you are always welcome to create a fresh account.</p>" +
                        "    <hr style='border: none; border-top: 1px solid #e5e7eb; margin: 20px 0;' />" +
                        "    <p style='font-size: 12px; color: #9ca3af;'>The SpeakIT Privacy & Security Team</p>" +
                        "  </div>" +
                        "</body>" +
                        "</html>",
                username);
        sendEmail(to, subject, content);
    }

    /**
     * Sends Welcome onboarding message.
     */
    public void sendWelcomeEmail(String to, String username) {
        String subject = "Welcome to SpeakIT!";
        String content = String.format(
                "<html>" +
                        "<body style='font-family: Arial, sans-serif; line-height: 1.6; color: #333; max-width: 600px; margin: 0 auto; padding: 20px;'>"
                        +
                        "  <div style='background-color: #10B981; padding: 20px; text-align: center; border-radius: 8px 8px 0 0;'>"
                        +
                        "    <h1 style='color: white; margin: 0; font-size: 24px;'>Welcome to SpeakIT!</h1>" +
                        "  </div>" +
                        "  <div style='border: 1px solid #e5e7eb; border-top: none; padding: 20px; border-radius: 0 0 8px 8px;'>"
                        +
                        "    <p>Hello <strong>%s</strong>,</p>" +
                        "    <p>We're thrilled to have you here! SpeakIT is designed to give your documents, web pages, and written stories a real, human voice using cutting edge AI text-to-speech technology.</p>"
                        +
                        "    <p>Here are a few things you can do next:</p>" +
                        "    <ul>" +
                        "      <li>Explore our voice profiles and languages.</li>" +
                        "      <li>Upload text or document files to generate MP3 assets.</li>" +
                        "      <li>Configure integration keys in your user dashboard.</li>" +
                        "    </ul>" +
                        "    <p>If you have any questions, our support team is always ready to help at <a href='mailto:support@mohitur.com'>support@mohitur.com</a>.</p>"
                        +
                        "    <hr style='border: none; border-top: 1px solid #e5e7eb; margin: 20px 0;' />" +
                        "    <p style='font-size: 12px; color: #9ca3af;'>Happy listening!<br />The SpeakIT Team</p>" +
                        "  </div>" +
                        "</body>" +
                        "</html>",
                username);
        sendEmail(to, subject, content);
    }

    /**
     * Sends a formatted HTML payment receipt to the user's registered email address.
     */
    public void sendPaymentReceiptEmail(
            String to,
            String recipientName,
            String planName,
            String amountFormatted,
            String paymentMethod,
            String status,
            String orderId,
            String transactionId,
            String issuedDate) {
        sendPaymentReceiptEmail(
                to, recipientName, planName, amountFormatted, paymentMethod,
                status, orderId, transactionId, issuedDate, null, null);
    }

    /**
     * Sends a formatted HTML payment receipt with an optional attached PDF receipt.
     */
    public void sendPaymentReceiptEmail(
            String to,
            String recipientName,
            String planName,
            String amountFormatted,
            String paymentMethod,
            String status,
            String orderId,
            String transactionId,
            String issuedDate,
            byte[] pdfAttachment,
            String pdfFilename) {
        String subject = "Your SpeakIT Payment Receipt — " + escapeHtml(planName);
        String attachmentNote = (pdfAttachment != null && pdfAttachment.length > 0)
                ? "<p style='font-size: 13px; color: #0F52BA; font-weight: 600;'>Your official branded PDF receipt is attached to this email.</p>"
                : "";
        String content = String.format(
                "<html>" +
                        "<body style='font-family: \"Instrument Sans\", Arial, sans-serif; line-height: 1.6; color: #111318; max-width: 600px; margin: 0 auto; padding: 20px;'>" +
                        "  <div style='background-color: #0F52BA; padding: 22px; text-align: left; border-radius: 8px 8px 0 0;'>" +
                        "    <h1 style='color: #ffffff; margin: 0; font-size: 20px;'>SpeakIT Payment Receipt</h1>" +
                        "    <p style='color: #dbeafe; margin: 4px 0 0; font-size: 13px;'>Issued: %s</p>" +
                        "  </div>" +
                        "  <div style='border: 1px solid #DCE0E6; border-top: none; padding: 22px; border-radius: 0 0 8px 8px; background: #ffffff;'>" +
                        "    <p style='margin-top: 0;'>Hello <strong>%s</strong>,</p>" +
                        "    <p>Here is the receipt for your SpeakIT billing transaction:</p>" +
                        "    %s" +
                        "    <table style='width: 100%%; border-collapse: collapse; margin: 16px 0;'>" +
                        "      <tr><td style='padding: 10px 8px; border-bottom: 1px solid #DCE0E6; color: #555B66;'>Subscription Plan</td><td style='padding: 10px 8px; border-bottom: 1px solid #DCE0E6; font-weight: 600; text-align: right;'>%s</td></tr>" +
                        "      <tr><td style='padding: 10px 8px; border-bottom: 1px solid #DCE0E6; color: #555B66;'>Amount</td><td style='padding: 10px 8px; border-bottom: 1px solid #DCE0E6; font-weight: 600; text-align: right;'>%s</td></tr>" +
                        "      <tr><td style='padding: 10px 8px; border-bottom: 1px solid #DCE0E6; color: #555B66;'>Payment Method</td><td style='padding: 10px 8px; border-bottom: 1px solid #DCE0E6; font-weight: 600; text-align: right;'>%s</td></tr>" +
                        "      <tr><td style='padding: 10px 8px; border-bottom: 1px solid #DCE0E6; color: #555B66;'>Status</td><td style='padding: 10px 8px; border-bottom: 1px solid #DCE0E6; font-weight: 600; text-align: right;'>%s</td></tr>" +
                        "      <tr><td style='padding: 10px 8px; border-bottom: 1px solid #DCE0E6; color: #555B66;'>Order ID</td><td style='padding: 10px 8px; border-bottom: 1px solid #DCE0E6; font-weight: 600; text-align: right;'>%s</td></tr>" +
                        "      <tr><td style='padding: 10px 8px; border-bottom: 1px solid #DCE0E6; color: #555B66;'>Transaction Reference</td><td style='padding: 10px 8px; border-bottom: 1px solid #DCE0E6; font-weight: 600; text-align: right;'>%s</td></tr>" +
                        "    </table>" +
                        "    <p style='font-size: 12px; color: #555B66; margin-bottom: 0;'>Computer-generated receipt from SpeakIT (speakit.mohitur.com).</p>" +
                        "  </div>" +
                        "</body>" +
                        "</html>",
                escapeHtml(issuedDate),
                escapeHtml(recipientName),
                attachmentNote,
                escapeHtml(planName),
                escapeHtml(amountFormatted),
                escapeHtml(paymentMethod),
                escapeHtml(status),
                escapeHtml(orderId),
                escapeHtml(transactionId));
        if (pdfAttachment != null && pdfAttachment.length > 0) {
            sendEmailWithAttachment(to, subject, content, pdfAttachment, pdfFilename, "application/pdf");
        } else {
            sendEmail(to, subject, content);
        }
    }

    private boolean shouldUseResend() {
        return "RESEND".equalsIgnoreCase(emailProvider)
                && resendApiKey != null
                && !resendApiKey.isBlank();
    }

    private void sendViaResendApi(
            String to,
            String subject,
            String htmlContent,
            byte[] attachmentBytes,
            String attachmentFilename) {
        try {
            String effectiveFrom = (resendFromEmail != null && !resendFromEmail.isBlank())
                    ? resendFromEmail
                    : fromEmail;

            Map<String, Object> payload = new HashMap<>();
            payload.put("from", effectiveFrom);
            payload.put("to", List.of(to));
            if (replyToEmail != null && !replyToEmail.isBlank()) {
                payload.put("reply_to", replyToEmail);
            }
            payload.put("subject", subject);
            payload.put("html", htmlContent);

            if (attachmentBytes != null && attachmentBytes.length > 0) {
                Map<String, Object> attachment = new HashMap<>();
                attachment.put("filename", attachmentFilename != null ? attachmentFilename : "receipt.pdf");
                attachment.put("content", Base64.getEncoder().encodeToString(attachmentBytes));
                payload.put("attachments", List.of(attachment));
            }

            String jsonPayload = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.resend.com/emails"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + resendApiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                log.info("Successfully sent email{} via Resend API to: {} with subject: {}",
                        attachmentBytes != null ? " with attachment" : "", to, subject);
            } else {
                log.error("Failed to send email via Resend API to: {} with subject: {}. Status Code: {}, Response: {}",
                        to, subject, response.statusCode(), response.body());
            }
        } catch (Exception e) {
            log.error("Exception while sending email via Resend API to: {} with subject: {}. Error: {}",
                    to, subject, e.getMessage(), e);
        }
    }

    private String escapeHtml(String input) {
        if (input == null) return "";
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
