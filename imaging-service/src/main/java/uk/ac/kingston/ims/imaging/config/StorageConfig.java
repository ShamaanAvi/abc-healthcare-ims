/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : StorageConfig.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Binds ims.storage.* and, with the s3 profile, builds the AWS
 *               SDK v2 S3Client (endpoint override and path-style access for
 *               MinIO, static credentials from the environment).
 *  Design ref : TRD 7.6, ADR-P5
 *  Traces to  : FR5, NFR5
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import uk.ac.kingston.ims.imaging.storage.StorageProperties;

import java.net.URI;

/** Storage wiring. */
@Configuration
@EnableConfigurationProperties(StorageProperties.class)
public class StorageConfig {

    /**
     * @param properties storage settings
     * @return S3 client for {@code S3ImageStorage}
     */
    @Bean(destroyMethod = "close")
    @Profile("s3")
    public S3Client s3Client(StorageProperties properties) {
        StorageProperties.S3 s3 = properties.s3();
        S3ClientBuilder builder = S3Client.builder()
                .region(Region.of(s3.region()))
                .forcePathStyle(s3.pathStyle());
        if (s3.endpoint() != null && !s3.endpoint().isBlank()) {
            builder.endpointOverride(URI.create(s3.endpoint())); // MinIO
        }
        if (s3.accessKey() != null && !s3.accessKey().isBlank()) {
            builder.credentialsProvider(StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(s3.accessKey(), s3.secretKey())));
        } else {
            builder.credentialsProvider(DefaultCredentialsProvider.builder().build());
        }
        return builder.build();
    }
}
