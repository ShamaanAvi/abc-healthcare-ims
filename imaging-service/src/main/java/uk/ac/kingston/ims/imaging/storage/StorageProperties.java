/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : StorageProperties.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Settings under ims.storage: local root directory for the
 *               default storage and bucket/endpoint/credentials for the
 *               optional S3 (MinIO) storage.
 *  Design ref : TRD 7.6, ADR-P5
 *  Traces to  : FR5, NFR5
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.nio.file.Path;

/**
 * @param localRoot root directory of {@link LocalImageStorage} (default {@code /data/images})
 * @param s3        settings of {@link S3ImageStorage}
 */
@ConfigurationProperties(prefix = "ims.storage")
public record StorageProperties(@DefaultValue("/data/images") Path localRoot, @DefaultValue S3 s3) {

    /**
     * @param bucket    bucket name
     * @param endpoint  endpoint override, e.g. {@code http://minio:9000}; blank for AWS
     * @param region    region (MinIO accepts any)
     * @param accessKey access key
     * @param secretKey secret key (never logged)
     * @param pathStyle path-style URLs, required by MinIO
     */
    public record S3(@DefaultValue("ims-images") String bucket, String endpoint,
                     @DefaultValue("eu-west-2") String region, String accessKey, String secretKey,
                     @DefaultValue("true") boolean pathStyle) {

        /** Hides the secret key if the record is ever printed. */
        @Override
        public String toString() {
            return "S3[bucket=" + bucket + ", endpoint=" + endpoint + ", region=" + region + ", secretKey=***]";
        }
    }
}
