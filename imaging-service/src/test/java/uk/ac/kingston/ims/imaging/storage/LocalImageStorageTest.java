/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service (tests)
 *  File       : LocalImageStorageTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests of LocalImageStorage on a temporary directory:
 *               store/load round trip, overwrite, delete, missing files and
 *               rejection of keys that would escape the root (path traversal).
 *  Design ref : TRD 7.6, ADR-P5
 *  Traces to  : FR5, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.storage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalImageStorageTest {

    private static final String KEY = "images/2026/12/0f8fad5b-d9cb-469f-a165-70867728950e";

    @TempDir
    Path root;

    private LocalImageStorage storage;

    @BeforeEach
    void setUp() {
        storage = new LocalImageStorage(new StorageProperties(root, null));
    }

    private static InputStream stream(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void store_thenLoad_returnsSameBytes_underKeyPath() throws IOException {
        storage.store(KEY, stream("hello"), 5, "image/png");

        assertThat(root.resolve(KEY)).exists();
        try (InputStream loaded = storage.load(KEY)) {
            assertThat(new String(loaded.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("hello");
        }
    }

    @Test
    void store_sameKeyTwice_replacesFile_andLeavesNoTempFiles() throws IOException {
        storage.store(KEY, stream("first"), 5, "image/png");
        storage.store(KEY, stream("second"), 6, "image/png");

        try (InputStream loaded = storage.load(KEY)) {
            assertThat(new String(loaded.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("second");
        }
        try (var files = Files.list(root.resolve(KEY).getParent())) {
            assertThat(files).hasSize(1);
        }
    }

    @Test
    void delete_removesFile_andIsIdempotent() {
        storage.store(KEY, stream("x"), 1, "image/png");
        storage.delete(KEY);
        storage.delete(KEY);
        assertThat(root.resolve(KEY)).doesNotExist();
    }

    @Test
    void load_missingFile_throwsStorageException() {
        assertThatThrownBy(() -> storage.load(KEY)).isInstanceOf(ImageStorageException.class)
                .hasMessage("Image file is missing");
    }

    @ParameterizedTest
    @ValueSource(strings = {"../outside", "images/../../etc/passwd", "/etc/passwd", "images\\x", "Images/X", ""})
    void unsafeKeys_areRejected(String key) {
        assertThatThrownBy(() -> storage.store(key, stream("x"), 1, "image/png"))
                .isInstanceOf(ImageStorageException.class).hasMessage("Invalid storage key");
    }
}
