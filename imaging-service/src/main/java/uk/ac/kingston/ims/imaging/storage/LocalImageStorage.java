/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : LocalImageStorage.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Default ImageStorage: files on a local directory (a Docker
 *               volume in compose). Keys map to relative paths; keys that
 *               would escape the root directory are rejected.
 *  Design ref : CWK1 Fig. 3 (LocalImageStorage), TRD 7.6, ADR-P5
 *  Traces to  : FR5, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.regex.Pattern;

/** Active unless the {@code s3} profile is on. */
@Component
@Profile("!s3")
public class LocalImageStorage implements ImageStorage {

    /** Keys are lower-case path segments of letters, digits and '-' only (e.g. images/2026/12/uuid). */
    private static final Pattern SAFE_KEY = Pattern.compile("[a-z0-9-]+(/[a-z0-9-]+)*");

    private static final Logger log = LoggerFactory.getLogger(LocalImageStorage.class);

    private final Path root;

    /**
     * @param properties storage settings ({@code ims.storage.local-root})
     */
    public LocalImageStorage(StorageProperties properties) {
        this.root = properties.localRoot().toAbsolutePath().normalize();
    }

    @Override
    public String store(String key, InputStream data, long size, String contentType) {
        Path target = resolve(key);
        Path temporary = null;
        try {
            Files.createDirectories(target.getParent());
            // Write to a temp file first, then move: readers never see half a file
            temporary = Files.createTempFile(target.getParent(), ".upload-", ".tmp");
            Files.copy(data, temporary, StandardCopyOption.REPLACE_EXISTING);
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            log.info("Image stored key={} sizeBytes={}", key, size);
            return key;
        } catch (IOException ioFailure) {
            deleteQuietly(temporary);
            throw new ImageStorageException("Image could not be stored", ioFailure);
        }
    }

    @Override
    public InputStream load(String key) {
        try {
            return Files.newInputStream(resolve(key));
        } catch (NoSuchFileException missing) {
            throw new ImageStorageException("Image file is missing", missing);
        } catch (IOException ioFailure) {
            throw new ImageStorageException("Image could not be read", ioFailure);
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException ioFailure) {
            throw new ImageStorageException("Image could not be deleted", ioFailure);
        }
    }

    /**
     * Maps a key to a path inside {@link #root}; rejects anything else (path traversal).
     */
    private Path resolve(String key) {
        if (key == null || !SAFE_KEY.matcher(key).matches()) {
            throw new ImageStorageException("Invalid storage key");
        }
        Path resolved = root.resolve(key).normalize();
        if (!resolved.startsWith(root)) {
            throw new ImageStorageException("Invalid storage key");
        }
        return resolved;
    }

    private static void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // best effort clean-up of a temp file
        }
    }
}
