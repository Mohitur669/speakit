package com.speakit.shared.util;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.net.URI;

/**
 * Shared Cloudflare R2 S3Client builder, credential validator, and object helpers.
 */
public final class R2ClientFactory {

    private R2ClientFactory() {}

    public static boolean isConfigured(String val) {
        return val != null && !val.trim().isEmpty() && !val.contains("${");
    }

    public static S3Client buildS3Client(String accountId, String accessKeyId, String secretAccessKey) {
        String endpoint = String.format("https://%s.r2.cloudflarestorage.com", accountId.trim());
        return S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKeyId.trim(), secretAccessKey.trim())
                ))
                .region(Region.of("auto"))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        .build())
                .build();
    }

    public static void putObject(
            S3Client s3Client,
            String bucketName,
            String key,
            String contentType,
            String cacheControl,
            RequestBody body) {
        PutObjectRequest putRequest = PutObjectRequest.builder()
                .bucket(bucketName.trim())
                .key(key)
                .contentType(contentType)
                .cacheControl(cacheControl)
                .build();
        s3Client.putObject(putRequest, body);
    }

    public static void deleteObject(S3Client s3Client, String bucketName, String key) {
        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(bucketName.trim())
                .key(key)
                .build());
    }

    public static String extractStorageKey(String storageKey, String url, String... prefixes) {
        if (storageKey != null && !storageKey.isBlank()) {
            return storageKey;
        }
        if (url != null && !url.isBlank() && prefixes != null) {
            for (String prefix : prefixes) {
                int idx = -1;
                if (url.startsWith(prefix)) {
                    idx = 0;
                } else {
                    String pathSegment = prefix.startsWith("/") ? prefix : "/" + prefix;
                    int segIdx = url.lastIndexOf(pathSegment);
                    if (segIdx >= 0) {
                        idx = prefix.startsWith("/") ? segIdx : segIdx + 1;
                    }
                }
                if (idx >= 0) {
                    String extracted = url.substring(idx);
                    int queryIdx = extracted.indexOf('?');
                    return queryIdx >= 0 ? extracted.substring(0, queryIdx) : extracted;
                }
            }
        }
        return null;
    }

    public static String buildPublicUrl(String publicUrl, String accountId, String bucketName, String key) {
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
