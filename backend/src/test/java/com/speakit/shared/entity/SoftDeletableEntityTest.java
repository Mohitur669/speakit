package com.speakit.shared.entity;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class SoftDeletableEntityTest {

    private static class SampleSoftDeletable extends SoftDeletableEntity {
    }

    @Test
    void initializeTemporalBounds_setsEffectiveStartDateWhenNullAndLeavesEndNull() {
        SampleSoftDeletable entity = new SampleSoftDeletable();

        entity.initializeTemporalBounds();

        assertNotNull(entity.getEffectiveStartDate(), "effectiveStartDate must default when null");
        assertNull(entity.getEffectiveEndDate(), "effectiveEndDate must remain null on creation");
        assertFalse(entity.isSoftDeleted());
    }

    @Test
    void initializeTemporalBounds_preservesExistingEffectiveStartDate() {
        OffsetDateTime explicitStart = OffsetDateTime.of(2025, 1, 15, 10, 30, 0, 0, ZoneOffset.UTC);
        SampleSoftDeletable entity = new SampleSoftDeletable();
        entity.setEffectiveStartDate(explicitStart);

        entity.initializeTemporalBounds();

        assertEquals(explicitStart, entity.getEffectiveStartDate());
    }

    @Test
    void markSoftDeleted_isIdempotentAndPreservesOriginalTimestamp() {
        SampleSoftDeletable entity = new SampleSoftDeletable();
        OffsetDateTime firstDeletion = OffsetDateTime.of(2026, 5, 1, 12, 0, 0, 0, ZoneOffset.UTC);
        OffsetDateTime secondDeletion = OffsetDateTime.of(2026, 5, 2, 12, 0, 0, 0, ZoneOffset.UTC);

        entity.markSoftDeleted(firstDeletion);
        assertTrue(entity.isSoftDeleted());
        assertEquals(firstDeletion, entity.getEffectiveEndDate());

        // Calling markSoftDeleted again must not overwrite the original effectiveEndDate
        entity.markSoftDeleted(secondDeletion);
        assertEquals(firstDeletion, entity.getEffectiveEndDate());
    }
}
