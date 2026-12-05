package com.speakit.auth.repository;

import com.speakit.auth.entity.PendingRegistration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface PendingRegistrationRepository extends JpaRepository<PendingRegistration, Long> {

    Optional<PendingRegistration> findFirstByEmailIgnoreCaseAndStatusOrderByCreatedAtDesc(String email, String status);

    Optional<PendingRegistration> findFirstByUsernameIgnoreCaseAndStatusOrderByCreatedAtDesc(String username, String status);

    @Modifying
    @Query("UPDATE PendingRegistration p SET p.status = 'EXPIRED' WHERE LOWER(TRIM(p.email)) = LOWER(TRIM(:email)) AND p.status = 'PENDING'")
    int expireActiveRegistrationsForEmail(@Param("email") String email);

    @Modifying
    @Query("UPDATE PendingRegistration p SET p.status = 'EXPIRED' WHERE p.expiresAt < :cutoff AND p.status = 'PENDING'")
    int expireStaleRegistrations(@Param("cutoff") LocalDateTime cutoff);

    @Modifying
    @Query("UPDATE PendingRegistration p SET p.effectiveEndDate = :deletedAt WHERE p.status = 'EXPIRED' AND p.updatedAt < :purgeCutoff AND p.effectiveEndDate IS NULL")
    int softDeleteExpiredRegistrationsOlderThan(@Param("purgeCutoff") LocalDateTime purgeCutoff,
                                                @Param("deletedAt") java.time.OffsetDateTime deletedAt);

    @Modifying
    @org.springframework.transaction.annotation.Transactional
    @Query(value = "DELETE FROM speakit_user.t_pending_registrations WHERE LOWER(TRIM(email)) = LOWER(TRIM(:email)) OR LOWER(TRIM(username)) = LOWER(TRIM(:username))", nativeQuery = true)
    int hardDeleteAllByEmailOrUsername(@Param("email") String email, @Param("username") String username);
}
