package com.speakit.auth.repository;

import com.speakit.auth.entity.OtpVerification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

public interface OtpVerificationRepository extends JpaRepository<OtpVerification, Long> {

    Optional<OtpVerification> findFirstByEmailIgnoreCaseAndPurposeAndConsumedFalseOrderByCreatedAtDesc(String email, String purpose);

    Optional<OtpVerification> findFirstByEmailAndPurposeAndConsumedFalseOrderByCreatedAtDesc(String email, String purpose);

    List<OtpVerification> findAllByEmailIgnoreCaseAndPurposeAndConsumedFalse(String email, String purpose);

    List<OtpVerification> findAllByEmailAndPurposeAndConsumedFalse(String email, String purpose);

    @Modifying
    @Query("UPDATE OtpVerification o SET o.consumed = true WHERE LOWER(TRIM(o.email)) = LOWER(TRIM(:email)) AND o.purpose = :purpose AND o.consumed = false")
    int invalidateExistingOtps(@Param("email") String email, @Param("purpose") String purpose);

    @Modifying
    @Query("UPDATE OtpVerification o SET o.effectiveEndDate = :deletedAt WHERE o.expiresAt < :now AND o.effectiveEndDate IS NULL")
    int softDeleteExpiredOtps(@Param("now") LocalDateTime now, @Param("deletedAt") OffsetDateTime deletedAt);

    @Modifying
    @Query("UPDATE OtpVerification o SET o.effectiveEndDate = :deletedAt WHERE o.user.id IN (SELECT u.id FROM User u WHERE u.emailVerified = false AND u.createdAt < :cutoff) AND o.effectiveEndDate IS NULL")
    int softDeleteOtpsForUnverifiedUsersOlderThan(@Param("cutoff") LocalDateTime cutoff, @Param("deletedAt") OffsetDateTime deletedAt);

    @Query(value = "SELECT * FROM speakit_user.t_otp_verifications WHERE user_id = :userId ORDER BY created_at DESC", nativeQuery = true)
    List<OtpVerification> findAllIncludingDeletedByUserId(@Param("userId") Long userId);

    @Modifying
    @Transactional
    @Query(value = "DELETE FROM speakit_user.t_otp_verifications WHERE user_id = :userId OR LOWER(TRIM(email)) = LOWER(TRIM(:email))", nativeQuery = true)
    int hardDeleteAllByUserIdOrEmail(@Param("userId") Long userId, @Param("email") String email);
}
