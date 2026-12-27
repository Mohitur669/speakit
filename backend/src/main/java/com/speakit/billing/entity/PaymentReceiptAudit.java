package com.speakit.billing.entity;

import com.speakit.shared.entity.SoftDeletableEntity;
import com.speakit.user.entity.User;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

/**
 * DB-only audit ledger capturing payment receipt download, inline PDF view,
 * and email delivery events.
 */
@Entity
@Table(name = "t_payment_receipt_audits", schema = "speakit_acc", indexes = {
    @Index(name = "idx_payment_receipt_audits_payment_id", columnList = "payment_id"),
    @Index(name = "idx_payment_receipt_audits_user_id", columnList = "user_id"),
    @Index(name = "idx_payment_receipt_audits_action_type", columnList = "action_type"),
    @Index(name = "idx_payment_receipt_audits_created_at", columnList = "created_at")
})
@SQLRestriction("effective_end_date IS NULL")
@SQLDelete(sql = "UPDATE speakit_acc.t_payment_receipt_audits SET effective_end_date = COALESCE(effective_end_date, CURRENT_TIMESTAMP) WHERE id = ? AND version = ?")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class PaymentReceiptAudit extends SoftDeletableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "payment_receipt_audit_seq")
    @SequenceGenerator(
        name = "payment_receipt_audit_seq",
        sequenceName = "payment_receipt_audit_seq",
        schema = "speakit_acc",
        allocationSize = 50
    )
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_id", nullable = false)
    private Payment payment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "action_type", nullable = false, length = 30)
    private String actionType; // DOWNLOAD_PDF, VIEW_PDF, EMAIL_RECEIPT

    @Column(name = "recipient_email", length = 255)
    private String recipientEmail;

    @Column(name = "status", nullable = false, length = 20)
    private String status; // SUCCESS, FAILED

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @Column(name = "user_agent", length = 500)
    private String userAgent;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;
}
