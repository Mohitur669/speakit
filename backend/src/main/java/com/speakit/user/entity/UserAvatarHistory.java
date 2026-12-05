package com.speakit.user.entity;

import com.speakit.shared.entity.SoftDeletableEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "t_user_avatar_history", schema = "speakit_user", indexes = {
    @Index(name = "idx_avatar_history_user_date", columnList = "user_id, action, created_at")
})
@SQLRestriction("effective_end_date IS NULL")
@SQLDelete(sql = "UPDATE speakit_user.t_user_avatar_history SET effective_end_date = COALESCE(effective_end_date, CURRENT_TIMESTAMP) WHERE id = ? AND version = ?")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class UserAvatarHistory extends SoftDeletableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "user_avatar_history_seq")
    @SequenceGenerator(
        name = "user_avatar_history_seq",
        sequenceName = "user_avatar_history_seq",
        schema = "speakit_user",
        allocationSize = 50
    )
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "avatar_url", length = 512)
    private String avatarUrl;

    @Column(name = "storage_key", length = 255)
    private String storageKey;

    @Column(name = "action", nullable = false, length = 20)
    private String action; // "UPLOAD" or "DELETE"

    @Column(name = "file_size_bytes")
    private Long fileSizeBytes;

    @Column(name = "mime_type", length = 50)
    private String mimeType;
}
