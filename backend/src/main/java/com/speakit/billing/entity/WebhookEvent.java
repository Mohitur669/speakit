package com.speakit.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Entity
@Table(name = "t_webhook_events", schema = "speakit_acc", indexes = {
    @Index(name = "idx_webhook_events_event_id", columnList = "event_id")
})
@SQLRestriction("effective_end_date IS NULL")
@SQLDelete(sql = "UPDATE speakit_acc.t_webhook_events SET effective_end_date = COALESCE(effective_end_date, CURRENT_TIMESTAMP) WHERE id = ?")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class WebhookEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "webhook_events_seq")
    @SequenceGenerator(
        name = "webhook_events_seq",
        sequenceName = "webhook_events_seq",
        schema = "speakit_acc",
        allocationSize = 50
    )
    private Long id;

    @Column(name = "event_id", unique = true, nullable = false, length = 100)
    private String eventId;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WebhookEventStatus status;

    @CreatedDate
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "effective_start_date", nullable = false, updatable = false)
    private OffsetDateTime effectiveStartDate;

    @Column(name = "effective_end_date")
    private OffsetDateTime effectiveEndDate;

    @PrePersist
    protected void initializeTemporalBounds() {
        if (this.effectiveStartDate == null) {
            this.effectiveStartDate = OffsetDateTime.now(ZoneOffset.UTC);
        }
    }
}
