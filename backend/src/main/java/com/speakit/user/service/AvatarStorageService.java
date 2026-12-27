package com.speakit.user.service;

import com.speakit.shared.util.R2ClientFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;

/**
 * Service managing user avatar upload, validation, and deletion.
 * Supports Cloudflare R2 (S3-compatible API) with public CDN distribution,
 * and graceful fallback to local disk storage when cloud credentials are unconfigured.
 */
@Service
@Slf4j
public class AvatarStorageService {

    private static final long MAX_FILE_SIZE = 2 * 1024 * 1024; // 2MB
    private static final List<String> ALLOWED_MIME_TYPES = Arrays.asList(
            "image/jpeg",
            "image/jpg",
            "image/png",
            "image/webp"
    );

    @Value("${cloudflare.r2.account-id:}")
    private String accountId;

    @Value("${cloudflare.r2.avatar.access-key-id:${cloudflare.r2.access-key-id:}}")
    private String accessKeyId;

    @Value("${cloudflare.r2.avatar.secret-access-key:${cloudflare.r2.secret-access-key:}}")
    private String secretAccessKey;

    @Value("${cloudflare.r2.avatar.bucket-name:${cloudflare.r2.bucket-name:}}")
    private String bucketName;

    @Value("${cloudflare.r2.public-url:}")
    private String publicUrl;

    private S3Client s3Client;
    private boolean r2Enabled = false;
    private final Path localFallbackDir = Paths.get("uploads", "avatars");

    @PostConstruct
    public void init() {
        if (R2ClientFactory.isConfigured(accountId) && R2ClientFactory.isConfigured(accessKeyId)
                && R2ClientFactory.isConfigured(secretAccessKey) && R2ClientFactory.isConfigured(bucketName)) {
            try {
                this.s3Client = R2ClientFactory.buildS3Client(accountId, accessKeyId, secretAccessKey);
                this.r2Enabled = true;
                log.info("Cloudflare R2 avatar storage client initialized successfully for bucket: {}", bucketName);
            } catch (Exception e) {
                log.error("Failed to initialize Cloudflare R2 S3 client. Falling back to local storage.", e);
                this.r2Enabled = false;
            }
        } else {
            log.info("Cloudflare R2 credentials not fully configured. Using local filesystem avatar storage.");
            this.r2Enabled = false;
        }

        try {
            Files.createDirectories(localFallbackDir);
        } catch (IOException e) {
            log.warn("Could not create local avatar fallback directory: {}", localFallbackDir, e);
        }
    }

    public record StoredAvatar(
            String avatarStorageKey,
            long fileSizeBytes,
            String mimeType
    ) {}

    public StoredAvatar storeAvatar(Long userId, MultipartFile file) throws IOException {
        validateFile(file);

        String contentType = file.getContentType();
        String extension = getFileExtension(file);
        long timestamp = System.currentTimeMillis();
        String key = String.format("avatars/u_%d_%d%s", userId, timestamp, extension);

        if (r2Enabled && s3Client != null) {
            try {
                String resolvedMime = contentType != null ? contentType : "image/jpeg";
                R2ClientFactory.putObject(
                        s3Client,
                        bucketName,
                        key,
                        resolvedMime,
                        "public, max-age=31536000, immutable",
                        RequestBody.fromBytes(file.getBytes())
                );
                log.info("Successfully uploaded avatar to Cloudflare R2: {}", key);

                return new StoredAvatar(
                        key,
                        file.getSize(),
                        resolvedMime
                );
            } catch (Exception e) {
                log.error("Failed to upload avatar to Cloudflare R2. Falling back to local storage.", e);
                // Fall through to local fallback below
            }
        }

        // Local storage fallback
        String fileName = String.format("u_%d_%d%s", userId, timestamp, extension);
        Path targetPath = localFallbackDir.resolve(fileName).normalize().toAbsolutePath();
        if (!targetPath.startsWith(localFallbackDir.toAbsolutePath().normalize())) {
            throw new SecurityException("Path traversal attempt detected in avatar filename: " + fileName);
        }
        Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
        log.info("Avatar saved to local storage: {}", targetPath);
        return new StoredAvatar(
                "avatars/" + fileName,
                file.getSize(),
                contentType != null ? contentType : "image/jpeg"
        );
    }

    public void deleteAvatar(String avatarUrl) {
        deleteAvatar(null, avatarUrl);
    }

    public void deleteAvatar(String storageKey, String avatarUrl) {
        String key = R2ClientFactory.extractStorageKey(storageKey, avatarUrl, "avatars/");

        try {
            if (r2Enabled && s3Client != null && key != null && !key.isBlank()) {
                R2ClientFactory.deleteObject(s3Client, bucketName, key);
                log.info("Deleted avatar from Cloudflare R2: {}", key);
            } else if (avatarUrl != null && avatarUrl.contains("/uploads/avatars/")) {
                String rawFileName = avatarUrl.substring(avatarUrl.lastIndexOf('/') + 1);
                if (rawFileName.matches("^[a-zA-Z0-9_.-]+$")) {
                    Path path = localFallbackDir.resolve(rawFileName).normalize().toAbsolutePath();
                    if (path.startsWith(localFallbackDir.toAbsolutePath().normalize())) {
                        Files.deleteIfExists(path);
                        log.info("Deleted local avatar: {}", path);
                    } else {
                        log.warn("Path traversal detected during avatar deletion: {}", rawFileName);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to delete avatar (key: {}, url: {}): {}", key, avatarUrl, e.getMessage());
        }
    }

    /**
     * Retrieves an InputStream for the user's avatar from private R2 or local fallback storage.
     */
    public java.io.InputStream getAvatarInputStream(String storageKey, String avatarUrl) throws IOException {
        String key = R2ClientFactory.extractStorageKey(storageKey, avatarUrl, "avatars/");
        if (r2Enabled && s3Client != null && key != null) {
            try {
                return s3Client.getObject(
                        software.amazon.awssdk.services.s3.model.GetObjectRequest.builder()
                                .bucket(bucketName)
                                .key(key)
                                .build()
                );
            } catch (Exception e) {
                log.warn("Failed to stream avatar from R2 (key: {}): {}", key, e.getMessage());
            }
        }

        if (key != null && key.startsWith("avatars/")) {
            String rawFileName = key.substring("avatars/".length());
            Path path = localFallbackDir.resolve(rawFileName).normalize().toAbsolutePath();
            if (path.startsWith(localFallbackDir.toAbsolutePath().normalize()) && Files.exists(path)) {
                return Files.newInputStream(path);
            }
        }
        if (avatarUrl != null && avatarUrl.contains("/uploads/avatars/")) {
            String rawFileName = avatarUrl.substring(avatarUrl.lastIndexOf('/') + 1);
            Path path = localFallbackDir.resolve(rawFileName).normalize().toAbsolutePath();
            if (path.startsWith(localFallbackDir.toAbsolutePath().normalize()) && Files.exists(path)) {
                return Files.newInputStream(path);
            }
        }
        return null;
    }

    public String resolveMediaType(String storageKey, String avatarUrl) {
        String candidate = (storageKey != null ? storageKey : (avatarUrl != null ? avatarUrl : "")).toLowerCase();
        if (candidate.endsWith(".png")) return "image/png";
        if (candidate.endsWith(".webp")) return "image/webp";
        return "image/jpeg";
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Avatar file must not be empty");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("Avatar file size exceeds the 2MB limit");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MIME_TYPES.contains(contentType.toLowerCase())) {
            throw new IllegalArgumentException("Invalid image format. Supported formats: JPEG, PNG, WebP");
        }
    }

    private String getFileExtension(MultipartFile file) {
        String contentType = file.getContentType();
        if (contentType != null) {
            String clean = contentType.toLowerCase().trim();
            if ("image/png".equals(clean)) return ".png";
            if ("image/webp".equals(clean)) return ".webp";
            if ("image/jpeg".equals(clean) || "image/jpg".equals(clean)) return ".jpg";
        }
        return ".jpg";
    }

    private String buildPublicUrl(String key) {
        if (publicUrl != null && !publicUrl.trim().isEmpty()) {
            String base = publicUrl.trim();
            if (base.endsWith("/")) {
                base = base.substring(0, base.length() - 1);
            }
            return base + "/" + key;
        }
        return String.format("https://%s.r2.cloudflarestorage.com/%s/%s", accountId.trim(), bucketName.trim(), key);
    }
}
