package com.speakit.shared.repository;

/**
 * Lightweight native-query projection for collecting R2/local storage keys
 * and public URLs across active and soft-deleted entities during account purge.
 */
public interface StorageObjectProjection {
    String getStorageKey();

    String getMediaUrl();
}
