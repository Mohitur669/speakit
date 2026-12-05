package com.speakit.auth.entity;

import com.speakit.shared.entity.SoftDeletableEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;

/**
 * Staging entity representing pre-verification registration requests.
 * Quarantines unverified signup attempts away from the primary users table
 * until 6-digit OTP email verification completes successfully.
 */
@Entity
@Table(name = "t_pending_registrations", schema = "speakit_user", indexes = {
    @Index(name = "idx_pending_reg_email", columnList = "email"),
    @Index(name = "idx_pending_reg_username", columnList = "username"),
    @Index(name = "idx_pending_reg_status", columnList = "status"),
    @Index(name = "idx_pending_reg_expires_at", columnList = "expires_at")
})
@SQLRestriction("effective_end_date IS NULL")
@SQLDelete(sql = "UPDATE speakit_user.t_pending_registrations SET effective_end_date = COALESCE(effective_end_date, CURRENT_TIMESTAMP) WHERE id = ? AND version = ?")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class PendingRegistration extends SoftDeletableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "pending_registrations_seq")
    @SequenceGenerator(
        name = "pending_registrations_seq",
        sequenceName = "pending_registrations_seq",
        schema = "speakit_user",
        allocationSize = 50
    )
    private Long id;

    @Column(nullable = false, length = 50)
    private String username;

    @Column(nullable = false, length = 100)
    private String email;

    @Column(name = "full_name", length = 100)
    private String fullName;

    @Column(name = "phone_number", length = 15)
    private String phoneNumber;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "otp_hash", nullable = false, length = 255)
    private String otpHash;

    @Column(name = "attempts_remaining", nullable = false)
    @Builder.Default
    private int attemptsRemaining = 5;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String status = "PENDING"; // PENDING, VERIFIED, EXPIRED

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;
}
