/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service (tests)
 *  File       : S3ImageStorageTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Unit tests of S3ImageStorage against an in-memory S3Client:
 *               bucket created on first start (AWS and MinIO "not found"
 *               forms), start-up fails when the store is unreachable,
 *               byte-exact round trip with content type and length, missing
 *               object, unreachable store on upload (also when the SDK
 *               retries a one-shot stream), idempotent delete.
 *               The live MinIO profile is checked by scripts/storage-check.sh.
 *  Design ref : CWK1 Fig. 3 (ImageStorage), TRD 7.6, ADR-P5
 *  Traces to  : FR5, NFR5
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.storage;

import org.junit.jupiter.api.Test;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.CreateBucketResponse;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectResponse;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketResponse;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class S3ImageStorageTest {

    private static final String BUCKET = "ims-images";
    private static final String KEY = "images/2026/12/0f8fad5b-d9cb-469f-a165-70867728950e";
    private static final byte[] PNG_BYTES = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 1, 2, (byte) 0xff};

    private static StorageProperties properties() {
        return new StorageProperties(Path.of("/unused"),
                new StorageProperties.S3(BUCKET, "http://minio:9000", "eu-west-2", "key", "secret", true));
    }

    @Test
    void start_createsBucket_whenAwsSaysNoSuchBucket() {
        FakeS3 s3 = new FakeS3();
        s3.missingBucketError = NoSuchBucketException.builder().statusCode(404).build();

        new S3ImageStorage(s3, properties());

        assertThat(s3.buckets).containsExactly(BUCKET);
    }

    @Test
    void start_createsBucket_whenMinioAnswersPlain404() {
        FakeS3 s3 = new FakeS3();
        s3.missingBucketError = (S3Exception) S3Exception.builder().statusCode(404).build();

        new S3ImageStorage(s3, properties());

        assertThat(s3.buckets).containsExactly(BUCKET);
    }

    @Test
    void start_keepsExistingBucket() {
        FakeS3 s3 = new FakeS3();
        s3.buckets.add(BUCKET);

        new S3ImageStorage(s3, properties());

        assertThat(s3.createCalls).isZero();
    }

    @Test
    void start_fails_whenStoreIsUnreachable() { // fail fast: no service that cannot store images
        FakeS3 s3 = new FakeS3();
        s3.unreachable = true;

        assertThatThrownBy(() -> new S3ImageStorage(s3, properties())).isInstanceOf(SdkClientException.class);
    }

    @Test
    void store_thenLoad_returnsSameBytes_withTypeAndLength() throws IOException {
        FakeS3 s3 = new FakeS3();
        s3.buckets.add(BUCKET);
        S3ImageStorage storage = new S3ImageStorage(s3, properties());

        String storedKey = storage.store(KEY, new ByteArrayInputStream(PNG_BYTES), PNG_BYTES.length, "image/png");

        assertThat(storedKey).isEqualTo(KEY);
        assertThat(s3.lastPut.bucket()).isEqualTo(BUCKET);
        assertThat(s3.lastPut.contentType()).isEqualTo("image/png");
        assertThat(s3.lastPut.contentLength()).isEqualTo(PNG_BYTES.length);
        try (InputStream loaded = storage.load(KEY)) {
            assertThat(loaded.readAllBytes()).isEqualTo(PNG_BYTES);
        }
    }

    @Test
    void load_missingObject_throwsStorageException() {
        FakeS3 s3 = new FakeS3();
        s3.buckets.add(BUCKET);
        S3ImageStorage storage = new S3ImageStorage(s3, properties());

        assertThatThrownBy(() -> storage.load(KEY))
                .isInstanceOf(ImageStorageException.class).hasMessage("Image file is missing");
    }

    @Test
    void store_whenStoreIsUnreachable_throwsStorageException() {
        FakeS3 s3 = new FakeS3();
        s3.buckets.add(BUCKET);
        S3ImageStorage storage = new S3ImageStorage(s3, properties());
        s3.unreachable = true;

        assertThatThrownBy(() -> storage.store(KEY, new ByteArrayInputStream(PNG_BYTES), PNG_BYTES.length,
                "image/png")).isInstanceOf(ImageStorageException.class).hasMessage("Image could not be stored");
    }

    @Test
    void store_whenSdkRetryCannotRereadStream_throwsStorageException() { // found in R07 with MinIO stopped
        FakeS3 s3 = new FakeS3();
        s3.buckets.add(BUCKET);
        S3ImageStorage storage = new S3ImageStorage(s3, properties());
        s3.retryOnOneShotStream = true;

        assertThatThrownBy(() -> storage.store(KEY, new ByteArrayInputStream(PNG_BYTES), PNG_BYTES.length,
                "image/png")).isInstanceOf(ImageStorageException.class).hasMessage("Image could not be stored");
    }

    @Test
    void delete_removesObject_andMissingKeyIsNotAnError() {
        FakeS3 s3 = new FakeS3();
        s3.buckets.add(BUCKET);
        S3ImageStorage storage = new S3ImageStorage(s3, properties());
        storage.store(KEY, new ByteArrayInputStream(PNG_BYTES), PNG_BYTES.length, "image/png");

        storage.delete(KEY);
        storage.delete(KEY);

        assertThat(s3.objects).isEmpty();
    }

    /** In-memory S3: the SDK's Consumer overloads used by S3ImageStorage delegate to these methods. */
    private static final class FakeS3 implements S3Client {
        private final Set<String> buckets = new HashSet<>();
        private final Map<String, byte[]> objects = new HashMap<>();
        private S3Exception missingBucketError = NoSuchBucketException.builder().statusCode(404).build();
        private boolean unreachable;
        private boolean retryOnOneShotStream;
        private int createCalls;
        private PutObjectRequest lastPut;

        private void failIfUnreachable() {
            if (unreachable) {
                throw SdkClientException.create("Unable to execute HTTP request: Connection refused");
            }
        }

        @Override
        public HeadBucketResponse headBucket(HeadBucketRequest request) {
            failIfUnreachable();
            if (!buckets.contains(request.bucket())) {
                throw missingBucketError;
            }
            return HeadBucketResponse.builder().build();
        }

        @Override
        public CreateBucketResponse createBucket(CreateBucketRequest request) {
            failIfUnreachable();
            createCalls++;
            buckets.add(request.bucket());
            return CreateBucketResponse.builder().build();
        }

        @Override
        public PutObjectResponse putObject(PutObjectRequest request, RequestBody body) {
            failIfUnreachable();
            if (retryOnOneShotStream) { // what the SDK throws when it retries a stream it cannot reset
                throw new IllegalStateException(
                        "Content input stream does not support mark/reset, and was already read once.");
            }
            try (InputStream content = body.contentStreamProvider().newStream()) {
                objects.put(request.bucket() + "/" + request.key(), content.readAllBytes());
            } catch (IOException readFailure) {
                throw new UncheckedIOException(readFailure);
            }
            lastPut = request;
            return PutObjectResponse.builder().build();
        }

        @Override
        public ResponseInputStream<GetObjectResponse> getObject(GetObjectRequest request) {
            failIfUnreachable();
            byte[] content = objects.get(request.bucket() + "/" + request.key());
            if (content == null) {
                throw NoSuchKeyException.builder().statusCode(404).build();
            }
            return new ResponseInputStream<>(GetObjectResponse.builder().build(),
                    AbortableInputStream.create(new ByteArrayInputStream(content)));
        }

        @Override
        public DeleteObjectResponse deleteObject(DeleteObjectRequest request) {
            failIfUnreachable();
            objects.remove(request.bucket() + "/" + request.key());
            return DeleteObjectResponse.builder().build();
        }

        @Override
        public String serviceName() {
            return "s3";
        }

        @Override
        public void close() {
            // nothing to release
        }
    }
}
