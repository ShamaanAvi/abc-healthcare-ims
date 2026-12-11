/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : S3ImageStorage.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : ImageStorage backed by an S3 bucket (AWS SDK v2). With an
 *               endpoint override it talks to MinIO in docker compose
 *               (profile s3). Creates the bucket on first start if needed.
 *               Every store failure, including an SDK retry of a one-shot
 *               upload stream, becomes ImageStorageException (R07).
 *  Design ref : CWK1 Fig. 3 (ImageStorage), TRD 7.6, ADR-P5
 *  Traces to  : FR5, NFR5
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.io.InputStream;

/** Active only with the {@code s3} profile; the {@link S3Client} comes from {@code StorageConfig}. */
@Component
@Profile("s3")
public class S3ImageStorage implements ImageStorage {

    private static final int HTTP_NOT_FOUND = 404;

    private static final Logger log = LoggerFactory.getLogger(S3ImageStorage.class);

    private final S3Client s3Client;
    private final String bucket;

    /**
     * Ensures the bucket exists, so a fresh MinIO works without manual set-up.
     *
     * @param s3Client   configured SDK client
     * @param properties storage settings ({@code ims.storage.s3.*})
     */
    public S3ImageStorage(S3Client s3Client, StorageProperties properties) {
        this.s3Client = s3Client;
        this.bucket = properties.s3().bucket();
        ensureBucket();
    }

    private void ensureBucket() {
        try {
            s3Client.headBucket(request -> request.bucket(bucket));
        } catch (NoSuchBucketException missing) {
            s3Client.createBucket(request -> request.bucket(bucket));
            log.info("Created S3 bucket bucket={}", bucket);
        } catch (S3Exception s3Failure) {
            if (s3Failure.statusCode() != HTTP_NOT_FOUND) {
                throw s3Failure;
            }
            s3Client.createBucket(request -> request.bucket(bucket));
            log.info("Created S3 bucket bucket={}", bucket);
        }
    }

    @Override
    public String store(String key, InputStream data, long size, String contentType) {
        try {
            s3Client.putObject(request -> request.bucket(bucket).key(key).contentType(contentType)
                    .contentLength(size), RequestBody.fromInputStream(data, size));
            log.info("Image stored in S3 key={} sizeBytes={}", key, size);
            return key;
        } catch (SdkException | IllegalStateException storeFailure) {
            // IllegalStateException: the SDK retried after a connection failure, but an upload stream
            // can be read only once (found in R07 with MinIO stopped); still a storage failure
            throw new ImageStorageException("Image could not be stored", storeFailure);
        }
    }

    @Override
    public InputStream load(String key) {
        try {
            return s3Client.getObject(request -> request.bucket(bucket).key(key));
        } catch (NoSuchKeyException missing) {
            throw new ImageStorageException("Image file is missing", missing);
        } catch (SdkException sdkFailure) {
            throw new ImageStorageException("Image could not be read", sdkFailure);
        }
    }

    @Override
    public void delete(String key) {
        try {
            s3Client.deleteObject(request -> request.bucket(bucket).key(key)); // missing key: no error in S3
        } catch (SdkException sdkFailure) {
            throw new ImageStorageException("Image could not be deleted", sdkFailure);
        }
    }
}
