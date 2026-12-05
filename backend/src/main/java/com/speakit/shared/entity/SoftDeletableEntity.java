package com.speakit.shared.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Bitemporal soft-deletable base entity following SCD-Type-2 temporal validity.
 * Rows with {@code effectiveEndDate == null} are active; ended rows carry the exact UTC end timestamp.
 */
@MappedSuperclass
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public abstract class SoftDeletableEntity extends BaseEntity {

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

    public boolean isSoftDeleted() {
        return this.effectiveEndDate != null;
    }

    /**
     * Marks this entity as ended idempotently; once {@code effectiveEndDate} is populated,
     * subsequent soft-delete calls preserve the original termination timestamp.
     */
    public void markSoftDeleted(OffsetDateTime timestamp) {
        if (this.effectiveEndDate == null) {
            this.effectiveEndDate = (timestamp != null) ? timestamp : OffsetDateTime.now(ZoneOffset.UTC);
        }
    }
}
