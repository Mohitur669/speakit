package com.speakit.tts.repository;

import com.speakit.shared.repository.StorageObjectProjection;
import com.speakit.tts.entity.TtsHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

public interface TtsHistoryRepository extends JpaRepository<TtsHistory, Long> {

    interface UnifiedHistoryEntryProjection {
        String getSourceType();
        Long getRecordId();
    }

    @Query(value = """
            SELECT sourceType, recordId, sortTime FROM (
                SELECT 'TTS' AS sourceType, t.id AS recordId, t.created_at AS sortTime
                FROM speakit_tts.t_tts_history t
                WHERE t.user_id = :userId AND t.effective_end_date IS NULL
                UNION ALL
                SELECT 'STT' AS sourceType, s.id AS recordId, COALESCE(s.updated_at, s.created_at) AS sortTime
                FROM speakit_stt.t_speech_to_text_requests s
                WHERE s.user_id = :userId
                  AND s.effective_end_date IS NULL
                  AND s.transcript IS NOT NULL
                  AND TRIM(s.transcript) <> ''
            ) unified
            ORDER BY sortTime DESC, recordId DESC
            """,
            countQuery = """
            SELECT (
                (SELECT COUNT(*) FROM speakit_tts.t_tts_history t
                 WHERE t.user_id = :userId AND t.effective_end_date IS NULL)
                +
                (SELECT COUNT(*) FROM speakit_stt.t_speech_to_text_requests s
                 WHERE s.user_id = :userId
                   AND s.effective_end_date IS NULL
                   AND s.transcript IS NOT NULL
                   AND TRIM(s.transcript) <> '')
            )
            """,
            nativeQuery = true)
    Page<UnifiedHistoryEntryProjection> findUnifiedHistoryByUserId(@Param("userId") Long userId, Pageable pageable);

    // Optimized paginated fetch for user dashboard avoiding N+1
    @Query("SELECT t FROM TtsHistory t WHERE t.user.id = :userId ORDER BY t.createdAt DESC")
    Page<TtsHistory> findRecentHistoryByUserId(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT COUNT(t) FROM TtsHistory t WHERE t.user.id = :userId AND t.createdAt >= :since")
    long countRecentByUserId(@Param("userId") Long userId, @Param("since") LocalDateTime since);

    @Query("SELECT COALESCE(SUM(t.characterCount), 0) FROM TtsHistory t WHERE t.user.id = :userId AND t.createdAt >= :since")
    long sumCharactersUsedSince(@Param("userId") Long userId, @Param("since") LocalDateTime since);

    @Modifying
    @Transactional
    @Query("UPDATE TtsHistory t SET t.effectiveEndDate = :deletedAt WHERE t.user.id = :userId AND t.effectiveEndDate IS NULL")
    void softDeleteAllByUserId(@Param("userId") Long userId, @Param("deletedAt") OffsetDateTime deletedAt);

    @Modifying
    @Transactional
    @Query("UPDATE TtsHistory t SET t.effectiveEndDate = :deletedAt WHERE t.id IN :ids AND t.user.id = :userId AND t.effectiveEndDate IS NULL")
    void softDeleteAllByIdInAndUserId(@Param("ids") List<Long> ids,
                                      @Param("userId") Long userId,
                                      @Param("deletedAt") OffsetDateTime deletedAt);

    @Query(value = "SELECT * FROM speakit_tts.t_tts_history WHERE user_id = :userId ORDER BY created_at DESC", nativeQuery = true)
    List<TtsHistory> findAllIncludingDeletedByUserId(@Param("userId") Long userId);

    @Query(value = "SELECT audio_storage_key AS storageKey, NULL AS mediaUrl FROM speakit_tts.t_tts_history WHERE user_id = :userId", nativeQuery = true)
    List<StorageObjectProjection> findAllStorageObjectsIncludingDeletedByUserId(@Param("userId") Long userId);

    @Modifying
    @Transactional
    @Query(value = "DELETE FROM speakit_tts.t_tts_history WHERE user_id = :userId", nativeQuery = true)
    void hardDeleteAllByUserId(@Param("userId") Long userId);

    java.util.Optional<TtsHistory> findByIdAndUserId(Long id, Long userId);

    List<TtsHistory> findAllByIdInAndUserId(List<Long> ids, Long userId);

    List<TtsHistory> findAllByUserId(Long userId);

    List<TtsHistory> findByUserIdAndCreatedAtGreaterThanEqualOrderByCreatedAtDesc(Long userId, LocalDateTime since);
}