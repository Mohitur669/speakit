package com.speakit.shared.util;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

import java.net.URI;

/**
 * Shared Cloudflare R2 S3Client builder and credential configuration helper.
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
}
