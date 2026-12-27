package com.speakit.user.repository;

import com.speakit.shared.repository.StorageObjectProjection;
import com.speakit.user.entity.UserAvatarHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

public interface UserAvatarHistoryRepository extends JpaRepository<UserAvatarHistory, Long> {

    @Query("SELECT COUNT(h) FROM UserAvatarHistory h WHERE h.user.id = :userId AND h.action = :action AND h.createdAt >= :since")
    long countByUserIdAndActionAndCreatedAtGreaterThanEqual(
            @Param("userId") Long userId,
            @Param("action") String action,
            @Param("since") LocalDateTime since
    );

    List<UserAvatarHistory> findTop10ByUserIdOrderByCreatedAtDesc(Long userId);

    List<UserAvatarHistory> findAllByUserId(Long userId);

    @Query(value = "SELECT * FROM speakit_user.t_user_avatar_history WHERE user_id = :userId ORDER BY created_at DESC", nativeQuery = true)
    List<UserAvatarHistory> findAllIncludingDeletedByUserId(@Param("userId") Long userId);

    @Query(value = "SELECT avatar_storage_key AS storageKey, NULL AS mediaUrl FROM speakit_user.t_user_avatar_history WHERE user_id = :userId", nativeQuery = true)
    List<StorageObjectProjection> findAllStorageObjectsIncludingDeletedByUserId(@Param("userId") Long userId);

    @Modifying
    @Transactional
    @Query(value = "DELETE FROM speakit_user.t_user_avatar_history WHERE user_id = :userId", nativeQuery = true)
    void hardDeleteAllByUserId(@Param("userId") Long userId);
}
