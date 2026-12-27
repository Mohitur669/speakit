package com.speakit.user.entity;

import com.speakit.billing.entity.PlanType;
import com.speakit.billing.entity.SubscriptionStatus;
import com.speakit.shared.entity.SoftDeletableEntity;

/**
 * User entity representing authenticated users with
 * credentials, subscription tier, and access control fields.
 */
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "t_users", schema = "speakit_user", indexes = {
        @Index(name = "idx_users_username", columnList = "username"),
        @Index(name = "idx_users_email", columnList = "email")
})
@SQLRestriction("effective_end_date IS NULL")
@SQLDelete(sql = "UPDATE speakit_user.t_users SET effective_end_date = COALESCE(effective_end_date, CURRENT_TIMESTAMP) WHERE id = ? AND version = ?")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class User extends SoftDeletableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "users_seq")
    @SequenceGenerator(name = "users_seq", sequenceName = "users_seq", schema = "speakit_user", allocationSize = 50)
    private Long id;

    @Column(unique = true, nullable = false, length = 50)
    private String username;

    @Column(name = "full_name", length = 100)
    private String fullName;

    @Column(unique = true, nullable = false, length = 100)
    private String email;

    @Column(name = "phone_number", unique = true, length = 15)
    private String phoneNumber;

    @Column(name = "avatar_storage_key", length = 512)
    private String avatarStorageKey;

    @Column(nullable = false)
    private String password;

    @Column(name = "is_active")
    @Builder.Default
    private boolean isActive = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "plan_type", nullable = false, length = 20)
    @ColumnDefault("'FREE'")
    @Builder.Default
    private PlanType planType = PlanType.FREE;

    @Enumerated(EnumType.STRING)
    @Column(name = "subscription_status", nullable = false, length = 20)
    @ColumnDefault("'ACTIVE'")
    @Builder.Default
    private SubscriptionStatus subscriptionStatus = SubscriptionStatus.ACTIVE;

    @Column(name = "plan_expiry")
    private java.time.LocalDateTime planExpiry;

    @Enumerated(EnumType.STRING)
    @Column(name = "pending_plan_type", length = 20)
    private PlanType pendingPlanType;

    @Column(name = "role", nullable = false, length = 20)
    @ColumnDefault("'USER'")
    @Builder.Default
    private String role = "USER";

    @Column(name = "session_version", nullable = false, columnDefinition = "bigint default 1")
    @Builder.Default
    private Long sessionVersion = 1L;

    @Column(name = "email_verified", nullable = false, columnDefinition = "boolean default false")
    @Builder.Default
    private boolean emailVerified = false;

    @Column(name = "account_status", nullable = false, length = 30)
    @ColumnDefault("'PENDING_VERIFICATION'")
    @Builder.Default
    private String accountStatus = "PENDING_VERIFICATION";

    @Column(name = "consent_accepted", nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private boolean consentAccepted = false;

    @Column(name = "consent_timestamp")
    private java.time.LocalDateTime consentTimestamp;

    // ── Usage Ledger ──────────────────────────────────────────────────────────
    // Write-forward accumulators: only ever incremented when a synthesis is
    // completed. NEVER decremented by history deletes. usageMonth tracks which
    // billing month these counters belong to; the service resets them to 0 when
    // a new calendar month begins.

    @Column(name = "monthly_tts_chars_used", nullable = false)
    @Builder.Default
    private long monthlyTtsCharsUsed = 0L;

    @Column(name = "monthly_stt_chars_used", nullable = false)
    @Builder.Default
    private long monthlySttCharsUsed = 0L;

    @Column(name = "usage_month", nullable = false)
    @Builder.Default
    private java.time.LocalDate usageMonth = java.time.LocalDate.now().withDayOfMonth(1);
}
