
package com.wms.persistence;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SnapshotManagerTest {

    @TempDir
    Path tempDir;

    private SnapshotManager snapshotManager;

    @BeforeEach
    void setUp() throws IOException {
        snapshotManager = new SnapshotManager(tempDir);
    }

    @Test
    void shouldCreateUniqueSnapshotDirectories() throws IOException {
        Path first = snapshotManager.createSnapshotDirectory();
        Path second = snapshotManager.createSnapshotDirectory();

        assertTrue(Files.isDirectory(first));
        assertTrue(Files.isDirectory(second));
        assertNotEquals(first, second);
    }

    @Test
    void shouldHaveNoCurrentSnapshotInitially() throws IOException {
        assertNull(snapshotManager.getCurrentSnapshot());
    }

    @Test
    void shouldPublishAndResolveCurrentSnapshot() throws IOException {
        Path snapshot = snapshotManager.createSnapshotDirectory();

        snapshotManager.publishSnapshot(snapshot);

        assertEquals(
                snapshot,
                snapshotManager.getCurrentSnapshot()
        );
    }

    @Test
    void shouldReplacePreviouslyPublishedSnapshot() throws IOException {
        Path first = snapshotManager.createSnapshotDirectory();
        Path second = snapshotManager.createSnapshotDirectory();

        snapshotManager.publishSnapshot(first);
        snapshotManager.publishSnapshot(second);

        assertEquals(
                second,
                snapshotManager.getCurrentSnapshot()
        );
    }

    @Test
    void shouldRejectSnapshotOutsideSnapshotsDirectory() {
        Path outsideDirectory = tempDir.resolve("outside");

        assertThrows(
                IllegalArgumentException.class,
                () -> snapshotManager.publishSnapshot(outsideDirectory)
        );
    }

    @Test
    void shouldRejectNonexistentSnapshotDirectory() {
        Path nonexistent = snapshotManager.getSnapshotsDirectory()
                .resolve("snapshot-12345678-1234-1234-1234-123456789012");

        assertThrows(
                IllegalArgumentException.class,
                () -> snapshotManager.publishSnapshot(nonexistent)
        );
    }

    @Test
    void shouldRejectInvalidManifestContent() throws IOException {
        Files.writeString(
                tempDir.resolve("CURRENT"),
                "../outside"
        );

        assertThrows(
                IllegalStateException.class,
                () -> snapshotManager.getCurrentSnapshot()
        );
    }

    @Test
    void shouldRejectManifestReferencingMissingSnapshot()
            throws IOException {

        Files.writeString(
                tempDir.resolve("CURRENT"),
                "snapshot-12345678-1234-1234-1234-123456789012"
        );

        assertThrows(
                IllegalStateException.class,
                () -> snapshotManager.getCurrentSnapshot()
        );
    }

    @Test
    void shouldPreservePreviousManifestWhenPublicationFails()
            throws IOException {

        Path validSnapshot =
                snapshotManager.createSnapshotDirectory();

        snapshotManager.publishSnapshot(validSnapshot);

        Path invalidSnapshot =
                snapshotManager.getSnapshotsDirectory()
                        .resolve("invalid-name");

        Files.createDirectory(invalidSnapshot);

        assertThrows(
                IllegalArgumentException.class,
                () -> snapshotManager.publishSnapshot(invalidSnapshot)
        );

        assertEquals(
                validSnapshot,
                snapshotManager.getCurrentSnapshot()
        );
    }
}
