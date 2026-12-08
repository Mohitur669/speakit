package com.speakit.user.repository;

/**
 * JPA repository for User entity providing data access
 * methods for authentication and user lookup operations.
 */
import com.speakit.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    Optional<User> findByEmail(String email);
    Optional<User> findByPhoneNumber(String phoneNumber);
    
    @Query("SELECT u FROM User u WHERE REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(u.phoneNumber, '+', ''), ' ', ''), '-', ''), '(', ''), ')', '') LIKE %:suffix")
    Optional<User> findByPhoneNumberSuffix(@Param("suffix") String suffix);
    
    Optional<User> findByUsernameOrEmail(String username, String email);

    @Query("SELECT u.id AS id, u.sessionVersion AS sessionVersion, u.planType AS planType, u.subscriptionStatus AS subscriptionStatus, u.planExpiry AS planExpiry, u.role AS role, u.isActive AS isActive FROM User u WHERE u.username = :username")
    Optional<UserSessionProjection> findSessionAndPlanByUsername(@Param("username") String username);

    @Modifying
    @Transactional
    @Query("UPDATE User u SET u.sessionVersion = u.sessionVersion + 1 WHERE u.username = :username")
    int incrementSessionVersion(@Param("username") String username);

    @Modifying
    @Transactional
    @Query("UPDATE User u SET u.effectiveEndDate = :deletedAt WHERE u.emailVerified = false AND u.createdAt < :cutoff AND u.effectiveEndDate IS NULL")
    int softDeleteUnverifiedUsersOlderThan(@Param("cutoff") java.time.LocalDateTime cutoff,
                                           @Param("deletedAt") java.time.OffsetDateTime deletedAt);

    /** Admin / audit lookup returning rows even when {@code effective_end_date} is populated. */
    @Query(value = "SELECT * FROM speakit_user.t_users WHERE id = :id", nativeQuery = true)
    Optional<User> findByIdIncludingDeleted(@Param("id") Long id);

    /** DPDP Act right-to-erasure permanent purge invoked exclusively by AuthService.deleteAccount. */
    @Modifying
    @Transactional
    @Query(value = "DELETE FROM speakit_user.t_users WHERE id = :userId", nativeQuery = true)
    void hardDeleteById(@Param("userId") Long userId);

    // ── Usage Ledger Atomic Increments ────────────────────────────────────────
    // Always increment, never decrement. If the stored usageMonth is behind the
    // current calendar month, reset both counters and update usageMonth first.

    /**
     * Atomically increments the TTS character accumulator for the current billing
     * month. Resets both counters to 0 and advances usageMonth when a new
     * calendar month has started since the last write.
     */
    @Modifying
    @Transactional
    @Query("""
        UPDATE User u SET
            u.monthlyTtsCharsUsed = CASE
                WHEN u.usageMonth IS NULL OR u.usageMonth < :currentMonth THEN :chars
                ELSE u.monthlyTtsCharsUsed + :chars
            END,
            u.monthlySttCharsUsed = CASE
                WHEN u.usageMonth IS NULL OR u.usageMonth < :currentMonth THEN 0
                ELSE u.monthlySttCharsUsed
            END,
            u.usageMonth = :currentMonth
        WHERE u.id = :userId
        """)
    int incrementTtsCharsUsed(@Param("userId") Long userId,
                              @Param("chars") long chars,
                              @Param("currentMonth") java.time.LocalDate currentMonth);

    @Modifying
    @Transactional
    @Query("""
        UPDATE User u SET
            u.monthlyTtsCharsUsed = CASE
                WHEN u.usageMonth IS NULL OR u.usageMonth < :currentMonth THEN :chars
                ELSE u.monthlyTtsCharsUsed + :chars
            END,
            u.monthlySttCharsUsed = CASE
                WHEN u.usageMonth IS NULL OR u.usageMonth < :currentMonth THEN 0
                ELSE u.monthlySttCharsUsed
            END,
            u.usageMonth = :currentMonth
        WHERE u.id = :userId
          AND (
                :limit <= 0
                OR (CASE WHEN u.usageMonth IS NULL OR u.usageMonth < :currentMonth THEN 0L ELSE (u.monthlyTtsCharsUsed + u.monthlySttCharsUsed) END) + :chars <= :limit
          )
        """)
    int tryConsumeTtsChars(@Param("userId") Long userId,
                           @Param("chars") long chars,
                           @Param("limit") long limit,
                           @Param("currentMonth") java.time.LocalDate currentMonth);

    /**
     * Atomically increments the STT character accumulator for the current billing
     * month. Resets both counters to 0 and advances usageMonth when a new
     * calendar month has started since the last write.
     */
    @Modifying
    @Transactional
    @Query("""
        UPDATE User u SET
            u.monthlySttCharsUsed = CASE
                WHEN u.usageMonth IS NULL OR u.usageMonth < :currentMonth THEN :chars
                ELSE u.monthlySttCharsUsed + :chars
            END,
            u.monthlyTtsCharsUsed = CASE
                WHEN u.usageMonth IS NULL OR u.usageMonth < :currentMonth THEN 0
                ELSE u.monthlyTtsCharsUsed
            END,
            u.usageMonth = :currentMonth
        WHERE u.id = :userId
        """)
    int incrementSttCharsUsed(@Param("userId") Long userId,
                              @Param("chars") long chars,
                              @Param("currentMonth") java.time.LocalDate currentMonth);

    @Modifying
    @Transactional
    @Query("""
        UPDATE User u SET
            u.monthlySttCharsUsed = CASE
                WHEN u.usageMonth IS NULL OR u.usageMonth < :currentMonth THEN :chars
                ELSE u.monthlySttCharsUsed + :chars
            END,
            u.monthlyTtsCharsUsed = CASE
                WHEN u.usageMonth IS NULL OR u.usageMonth < :currentMonth THEN 0
                ELSE u.monthlyTtsCharsUsed
            END,
            u.usageMonth = :currentMonth
        WHERE u.id = :userId
          AND (
                :limit <= 0
                OR (CASE WHEN u.usageMonth IS NULL OR u.usageMonth < :currentMonth THEN 0L ELSE (u.monthlyTtsCharsUsed + u.monthlySttCharsUsed) END) + :chars <= :limit
          )
        """)
    int tryConsumeSttChars(@Param("userId") Long userId,
                           @Param("chars") long chars,
                           @Param("limit") long limit,
                           @Param("currentMonth") java.time.LocalDate currentMonth);

    @Modifying
    @Transactional
    @Query("""
        UPDATE User u SET
            u.monthlyTtsCharsUsed = CASE
                WHEN u.usageMonth IS NULL OR u.usageMonth < :currentMonth THEN 0L
                WHEN u.monthlyTtsCharsUsed <= :chars THEN 0L
                ELSE (u.monthlyTtsCharsUsed - :chars)
            END
        WHERE u.id = :userId
        """)
    int refundTtsCharsUsed(@Param("userId") Long userId,
                           @Param("chars") long chars,
                           @Param("currentMonth") java.time.LocalDate currentMonth);

    @Modifying
    @Transactional
    @Query("""
        UPDATE User u SET
            u.monthlySttCharsUsed = CASE
                WHEN u.usageMonth IS NULL OR u.usageMonth < :currentMonth THEN 0L
                WHEN u.monthlySttCharsUsed <= :chars THEN 0L
                ELSE (u.monthlySttCharsUsed - :chars)
            END
        WHERE u.id = :userId
        """)
    int refundSttCharsUsed(@Param("userId") Long userId,
                           @Param("chars") long chars,
                           @Param("currentMonth") java.time.LocalDate currentMonth);

    /** Reads the current ledger values as a lightweight projection — avoids
     * loading the full User entity for usage checks.
     */
    @Query("SELECT u.monthlyTtsCharsUsed AS ttsChars, u.monthlySttCharsUsed AS sttChars, u.usageMonth AS usageMonth FROM User u WHERE u.id = :userId")
    java.util.Optional<UsageLedgerProjection> findUsageLedgerById(@Param("userId") Long userId);

    @Query("SELECT u FROM User u WHERE u.pendingPlanType IS NOT NULL AND u.planExpiry IS NOT NULL AND u.planExpiry <= :now")
    java.util.List<User> findUsersWithDuePendingDowngrade(@Param("now") java.time.LocalDateTime now);

    static java.util.Optional<Long> findCurrentMonthUsageCharsIfActive(UserRepository userRepository, Long userId) {
        if (userRepository == null || userId == null) {
            return java.util.Optional.empty();
        }
        java.time.LocalDate currentMonth = java.time.LocalDate.now().withDayOfMonth(1);
        return userRepository.findUsageLedgerById(userId)
                .flatMap(ledger -> resolveCurrentMonthChars(
                        ledger.getUsageMonth(),
                        ledger.getTtsChars(),
                        ledger.getSttChars(),
                        currentMonth));
    }

    static long getCurrentMonthUsageChars(UserRepository userRepository, Long userId) {
        return findCurrentMonthUsageCharsIfActive(userRepository, userId).orElse(0L);
    }

    static long getCurrentMonthUsageChars(com.speakit.user.entity.User user) {
        if (user == null) {
            return 0L;
        }
        return resolveCurrentMonthChars(
                user.getUsageMonth(),
                user.getMonthlyTtsCharsUsed(),
                user.getMonthlySttCharsUsed(),
                java.time.LocalDate.now().withDayOfMonth(1)
        ).orElse(0L);
    }

    private static java.util.Optional<Long> resolveCurrentMonthChars(
            java.time.LocalDate usageMonth,
            Long ttsChars,
            Long sttChars,
            java.time.LocalDate currentMonth
    ) {
        if (usageMonth == null || usageMonth.isBefore(currentMonth)) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of((ttsChars != null ? ttsChars : 0L) + (sttChars != null ? sttChars : 0L));
    }
}
