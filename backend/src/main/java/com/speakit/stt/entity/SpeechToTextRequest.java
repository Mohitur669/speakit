package com.speakit.stt.entity;

import com.speakit.shared.entity.SoftDeletableEntity;
import com.speakit.user.entity.User;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;

@Entity
@Table(name = "t_speech_to_text_requests", schema = "speakit_stt")
@SQLRestriction("effective_end_date IS NULL")
@SQLDelete(sql = "UPDATE speakit_stt.t_speech_to_text_requests SET effective_end_date = COALESCE(effective_end_date, CURRENT_TIMESTAMP) WHERE id = ? AND version = ?")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class SpeechToTextRequest extends SoftDeletableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "stt_seq")
    @SequenceGenerator(
        name = "stt_seq",
        sequenceName = "stt_seq",
        schema = "speakit_stt",
        allocationSize = 50
    )
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 20)
    private String provider;

    @Column(name = "audio_duration_seconds")
    private Integer audioDurationSeconds;

    @Column(name = "audio_size_bytes")
    private Long audioSizeBytes;

    @Column(length = 50)
    private String language;

    @Column(name = "transcript_length")
    private Integer transcriptLength;

    @Column(name = "transcript", columnDefinition = "TEXT")
    private String transcript;

    @Column(name = "transliteration", columnDefinition = "TEXT")
    private String transliteration;

    @Column(name = "processing_mode", length = 30)
    private String processingMode;

    @Column(name = "original_filename", length = 255)
    private String originalFilename;

    @Column(name = "audio_url", length = 512)
    private String audioUrl;

    @Column(name = "storage_key", length = 512)
    private String storageKey;

    @Column(name = "session_id", length = 64)
    private String sessionId;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}
