package com.speakit.stt.entity;

import com.speakit.shared.entity.SoftDeletableEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "t_live_session_turns", schema = "speakit_stt")
@SQLRestriction("effective_end_date IS NULL")
@SQLDelete(sql = "UPDATE speakit_stt.t_live_session_turns SET effective_end_date = COALESCE(effective_end_date, CURRENT_TIMESTAMP) WHERE id = ? AND version = ?")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class LiveSessionTurn extends SoftDeletableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "live_session_turn_seq")
    @SequenceGenerator(
        name = "live_session_turn_seq",
        sequenceName = "live_session_turn_seq",
        schema = "speakit_stt",
        allocationSize = 50
    )
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id", nullable = false)
    private SpeechToTextRequest request;

    @Column(name = "turn_index", nullable = false)
    private Integer turnIndex;

    @Column(name = "speaker_role", nullable = false, length = 16)
    private String speakerRole; // "PERSON_A", "PERSON_B", "SOLO"

    @Column(name = "speaker_name", nullable = false, length = 64)
    private String speakerName;

    @Column(name = "source_language", nullable = false, length = 16)
    private String sourceLanguage;

    @Column(name = "original_text", nullable = false, columnDefinition = "TEXT")
    private String originalText;

    @Column(name = "target_language", length = 16)
    private String targetLanguage;

    @Column(name = "translated_text", columnDefinition = "TEXT")
    private String translatedText;

    @Column(name = "character_count", nullable = false)
    private Integer characterCount;
}
