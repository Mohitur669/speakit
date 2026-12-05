package com.speakit.parameter.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Entity
@Table(name = "t_system_parameters", schema = "speakit_common")
@SQLRestriction("effective_end_date IS NULL")
@SQLDelete(sql = "UPDATE speakit_common.t_system_parameters SET effective_end_date = COALESCE(effective_end_date, CURRENT_TIMESTAMP) WHERE parameter_name = ? AND version = ?")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemParameter {

    @Id
    @Column(name = "parameter_name", length = 100)
    private String parameterName;

    @Column(name = "parameter_value", columnDefinition = "TEXT")
    private String parameterValue;

    @Column(length = 255)
    private String description;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "updated_by", nullable = false, length = 50)
    @Builder.Default
    private String updatedBy = "SYSTEM";

    @Version
    private Long version;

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
