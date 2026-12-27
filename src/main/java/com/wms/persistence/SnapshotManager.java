
package com.wms.persistence;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Manages versioned WMS data snapshots.
 *
 * A snapshot is published only after its directory has been
 * fully prepared. The CURRENT manifest identifies the active snapshot.
 */
public final class SnapshotManager {

    private static final String SNAPSHOTS_DIRECTORY = "snapshots";
    private static final String CURRENT_FILE = "CURRENT";

    private static final Pattern SNAPSHOT_NAME_PATTERN =
            Pattern.compile("snapshot-[a-f0-9-]{36}");

    private final Path dataDirectory;
    private final Path snapshotsDirectory;

    public SnapshotManager(Path dataDirectory) throws IOException {

        this.dataDirectory = Objects.requireNonNull(
                dataDirectory,
                "Data directory cannot be null."
        ).toAbsolutePath().normalize();

        this.snapshotsDirectory =
                this.dataDirectory.resolve(SNAPSHOTS_DIRECTORY);

        Files.createDirectories(this.snapshotsDirectory);
    }

    /**
     * Creates a unique directory for a new snapshot.
     */
    public Path createSnapshotDirectory() throws IOException {

        String snapshotName =
                "snapshot-" + UUID.randomUUID();

        Path snapshotDirectory =
                snapshotsDirectory.resolve(snapshotName);

        return Files.createDirectory(snapshotDirectory);
    }

    /**
     * Publishes a completed snapshot by atomically replacing CURRENT.
     */
    public void publishSnapshot(Path snapshotDirectory)
            throws IOException {

        Objects.requireNonNull(
                snapshotDirectory,
                "Snapshot directory cannot be null."
        );

        Path normalizedSnapshot =
                snapshotDirectory.toAbsolutePath().normalize();

        if (!normalizedSnapshot.getParent()
                .equals(snapshotsDirectory)) {
            throw new IllegalArgumentException(
                    "Snapshot must be inside the snapshots directory."
            );
        }

        if (!Files.isDirectory(normalizedSnapshot)) {
            throw new IllegalArgumentException(
                    "Snapshot directory does not exist."
            );
        }

        String snapshotName =
                normalizedSnapshot.getFileName().toString();

        if (!SNAPSHOT_NAME_PATTERN.matcher(snapshotName).matches()) {
            throw new IllegalArgumentException(
                    "Invalid snapshot directory name."
            );
        }

        Path temporaryManifest = Files.createTempFile(
                dataDirectory,
                "CURRENT-",
                ".tmp"
        );

        try {
            Files.writeString(
                    temporaryManifest,
                    snapshotName + System.lineSeparator(),
                    StandardCharsets.UTF_8
            );

            try {
                Files.move(
                        temporaryManifest,
                        dataDirectory.resolve(CURRENT_FILE),
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE
                );
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(
                        temporaryManifest,
                        dataDirectory.resolve(CURRENT_FILE),
                        StandardCopyOption.REPLACE_EXISTING
                );
            }
        } finally {
            Files.deleteIfExists(temporaryManifest);
        }
    }

    /**
     * Returns the currently published snapshot, or null if none exists.
     */
    public Path getCurrentSnapshot() throws IOException {

        Path manifest = dataDirectory.resolve(CURRENT_FILE);

        if (!Files.exists(manifest)) {
            return null;
        }

        String snapshotName = Files.readString(
                manifest,
                StandardCharsets.UTF_8
        ).trim();

        if (!SNAPSHOT_NAME_PATTERN.matcher(snapshotName).matches()) {
            throw new IllegalStateException(
                    "CURRENT manifest contains an invalid snapshot name."
            );
        }

        Path snapshotDirectory =
                snapshotsDirectory.resolve(snapshotName).normalize();

        if (!snapshotDirectory.getParent().equals(snapshotsDirectory)
                || !Files.isDirectory(snapshotDirectory)) {
            throw new IllegalStateException(
                    "CURRENT references a missing snapshot."
            );
        }

        return snapshotDirectory;
    }

    public Path getDataDirectory() {
        return dataDirectory;
    }

    public Path getSnapshotsDirectory() {
        return snapshotsDirectory;
    }
}
