package com.speakit.stt.repository;

import com.speakit.stt.entity.LiveSessionTurn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

public interface LiveSessionTurnRepository extends JpaRepository<LiveSessionTurn, Long> {

    List<LiveSessionTurn> findByRequestIdOrderByTurnIndexAsc(Long requestId);

    @Modifying
    @Query("UPDATE LiveSessionTurn t SET t.effectiveEndDate = :deletedAt WHERE t.request.id = :requestId AND t.effectiveEndDate IS NULL")
    void softDeleteByRequestId(@Param("requestId") Long requestId, @Param("deletedAt") OffsetDateTime deletedAt);

    @Modifying
    @Transactional
    @Query("UPDATE LiveSessionTurn t SET t.effectiveEndDate = :deletedAt WHERE t.request.id IN :requestIds AND t.request.user.id = :userId AND t.effectiveEndDate IS NULL")
    void softDeleteAllByRequestIdInAndUserId(@Param("requestIds") List<Long> requestIds,
                                             @Param("userId") Long userId,
                                             @Param("deletedAt") OffsetDateTime deletedAt);

    @Modifying
    @Transactional
    @Query("UPDATE LiveSessionTurn t SET t.effectiveEndDate = :deletedAt WHERE t.request.user.id = :userId AND t.effectiveEndDate IS NULL")
    void softDeleteAllByUserId(@Param("userId") Long userId, @Param("deletedAt") OffsetDateTime deletedAt);

    @Query(value = "SELECT * FROM speakit_stt.t_live_session_turns WHERE request_id = :requestId ORDER BY turn_index ASC", nativeQuery = true)
    List<LiveSessionTurn> findByRequestIdIncludingDeletedOrderByTurnIndexAsc(@Param("requestId") Long requestId);

    @Modifying
    @Transactional
    @Query(value = "DELETE FROM speakit_stt.t_live_session_turns WHERE request_id IN (SELECT id FROM speakit_stt.t_speech_to_text_requests WHERE user_id = :userId)", nativeQuery = true)
    void hardDeleteAllByUserId(@Param("userId") Long userId);
}
