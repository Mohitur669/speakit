package com.speakit.stt.repository;

import com.speakit.shared.repository.StorageObjectProjection;
import com.speakit.stt.entity.SpeechToTextRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

public interface SpeechToTextRequestRepository extends JpaRepository<SpeechToTextRequest, Long> {

    String LIVE_SESSION_PREDICATE = """
            (
                LOWER(COALESCE(r.processingMode, '')) = 'conversation'
                OR LOWER(COALESCE(r.provider, '')) = 'live'
                OR LOWER(COALESCE(r.originalFilename, '')) LIKE '%live conversation%'
                OR LOWER(COALESCE(r.originalFilename, '')) LIKE '%live session%'
                OR r.transcript LIKE '%↳ [%'
                OR r.transcript LIKE '%[Speaker%'
                OR r.transcript LIKE '%[Person%'
            )
            """;

    @Query("SELECT r FROM SpeechToTextRequest r WHERE r.user.id = :userId AND r.transcript IS NOT NULL AND TRIM(r.transcript) != '' ORDER BY COALESCE(r.updatedAt, r.createdAt) DESC")
    Page<SpeechToTextRequest> findByUserIdOrderByCreatedAtDesc(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT r FROM SpeechToTextRequest r WHERE r.user.id = :userId AND r.transcript IS NOT NULL AND TRIM(r.transcript) != '' AND "
            + LIVE_SESSION_PREDICATE
            + " ORDER BY COALESCE(r.updatedAt, r.createdAt) DESC")
    Page<SpeechToTextRequest> findLiveHistoryByUserId(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT r FROM SpeechToTextRequest r WHERE r.user.id = :userId AND r.transcript IS NOT NULL AND TRIM(r.transcript) != '' AND NOT "
            + LIVE_SESSION_PREDICATE
            + " ORDER BY COALESCE(r.updatedAt, r.createdAt) DESC")
    Page<SpeechToTextRequest> findSttOnlyHistoryByUserId(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT r FROM SpeechToTextRequest r WHERE r.id = :id AND r.user.id = :userId")
    java.util.Optional<SpeechToTextRequest> findByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    @Query("SELECT r FROM SpeechToTextRequest r WHERE r.sessionId = :sessionId AND r.user.id = :userId")
    java.util.Optional<SpeechToTextRequest> findBySessionIdAndUserId(@Param("sessionId") String sessionId, @Param("userId") Long userId);

    @Query("SELECT r FROM SpeechToTextRequest r WHERE r.id IN :ids AND r.user.id = :userId")
    List<SpeechToTextRequest> findAllByIdInAndUserId(@Param("ids") List<Long> ids, @Param("userId") Long userId);

    @Query("SELECT r FROM SpeechToTextRequest r WHERE r.user.id = :userId")
    List<SpeechToTextRequest> findAllByUserId(@Param("userId") Long userId);

    @Modifying
    @Transactional
    @Query("UPDATE SpeechToTextRequest r SET r.effectiveEndDate = :deletedAt WHERE r.id IN :ids AND r.user.id = :userId AND r.effectiveEndDate IS NULL")
    void softDeleteAllByIdInAndUserId(@Param("ids") List<Long> ids,
                                      @Param("userId") Long userId,
                                      @Param("deletedAt") OffsetDateTime deletedAt);

    @Modifying
    @Transactional
    @Query("UPDATE SpeechToTextRequest r SET r.effectiveEndDate = :deletedAt WHERE r.user.id = :userId AND r.effectiveEndDate IS NULL")
    void softDeleteAllByUserId(@Param("userId") Long userId, @Param("deletedAt") OffsetDateTime deletedAt);

    @Query(value = "SELECT * FROM speakit_stt.t_speech_to_text_requests WHERE user_id = :userId ORDER BY created_at DESC", nativeQuery = true)
    List<SpeechToTextRequest> findAllIncludingDeletedByUserId(@Param("userId") Long userId);

    @Query(value = "SELECT audio_storage_key AS storageKey, NULL AS mediaUrl FROM speakit_stt.t_speech_to_text_requests WHERE user_id = :userId", nativeQuery = true)
    List<StorageObjectProjection> findAllStorageObjectsIncludingDeletedByUserId(@Param("userId") Long userId);

    @Modifying
    @Transactional
    @Query(value = "DELETE FROM speakit_stt.t_speech_to_text_requests WHERE user_id = :userId", nativeQuery = true)
    void hardDeleteAllByUserId(@Param("userId") Long userId);

    @Query("SELECT COALESCE(SUM(r.transcriptLength), 0) FROM SpeechToTextRequest r WHERE r.user.id = :userId AND r.createdAt >= :since")
    long sumCharactersUsedSince(@Param("userId") Long userId, @Param("since") java.time.LocalDateTime since);

    List<SpeechToTextRequest> findByUserIdAndCreatedAtGreaterThanEqualOrderByCreatedAtDesc(Long userId, java.time.LocalDateTime since);
}
