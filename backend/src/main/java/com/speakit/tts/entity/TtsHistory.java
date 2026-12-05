package com.speakit.tts.entity;
import com.speakit.user.entity.User;
import com.speakit.shared.entity.SoftDeletableEntity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "t_tts_history", schema = "speakit_tts", indexes = {
    @Index(name = "idx_tts_history_user_id", columnList = "user_id"),
    @Index(name = "idx_tts_history_created_at", columnList = "created_at")
})
@SQLRestriction("effective_end_date IS NULL")
@SQLDelete(sql = "UPDATE speakit_tts.t_tts_history SET effective_end_date = COALESCE(effective_end_date, CURRENT_TIMESTAMP) WHERE id = ? AND version = ?")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class TtsHistory extends SoftDeletableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "tts_history_seq")
    @SequenceGenerator(
        name = "tts_history_seq",
        sequenceName = "tts_history_seq",
        schema = "speakit_tts",
        allocationSize = 50
    )
    private Long id;

    // LAZY fetch avoids loading User unless explicitly requested
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "voice_id", nullable = false, length = 50)
    private String voiceId;

    @Column(name = "voice_name", length = 100)
    private String voiceName;

    @Column(name = "voice_type", nullable = false, length = 20, columnDefinition = "VARCHAR(20) DEFAULT 'STANDARD'")
    private String voiceType; // STANDARD, NEURAL, NATURAL

    @Column(name = "output_format", nullable = false, length = 10)
    private String outputFormat;

    @Column(name = "character_count", nullable = false)
    private int characterCount;
    
    @Column(name = "text_snippet", length = 100)
    private String textSnippet;

    @Column(name = "full_text", columnDefinition = "TEXT")
    private String fullText;

    @Column(name = "audio_url", length = 512)
    private String audioUrl;

    @Column(name = "storage_key", length = 255)
    private String storageKey;
}
