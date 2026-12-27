
package com.wms.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FileManagerTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void shouldCreateDataDirectoryAndWriteCsv()
            throws IOException {

        Path dataDirectory = temporaryDirectory.resolve("data");
        FileManager manager = new FileManager(dataDirectory);

        manager.writeCsv(
                "users.csv",
                List.of(
                        List.of("ID", "Name"),
                        List.of("1", "Ashique")
                )
        );

        assertTrue(Files.exists(dataDirectory.resolve("users.csv")));
    }

    @Test
    void shouldReadWrittenCsv()
            throws IOException {

        FileManager manager = new FileManager(temporaryDirectory);

        List<List<String>> original = List.of(
                List.of("ID", "Name"),
                List.of("1", "Ashique"),
                List.of("2", "Bimohit")
        );

        manager.writeCsv("users.csv", original);

        assertEquals(
                original,
                manager.readCsv("users.csv")
        );
    }

    @Test
    void shouldReturnEmptyListWhenFileDoesNotExist()
            throws IOException {

        FileManager manager = new FileManager(temporaryDirectory);

        assertTrue(manager.readCsv("missing.csv").isEmpty());
    }

    @Test
    void shouldReplaceExistingFile()
            throws IOException {

        FileManager manager = new FileManager(temporaryDirectory);

        manager.writeCsv(
                "users.csv",
                List.of(List.of("1", "Old name"))
        );

        manager.writeCsv(
                "users.csv",
                List.of(List.of("1", "New name"))
        );

        assertEquals(
                List.of(List.of("1", "New name")),
                manager.readCsv("users.csv")
        );
    }

    @Test
    void shouldRejectPathTraversal() {
        FileManager manager = new FileManager(temporaryDirectory);

        assertThrows(
                IllegalArgumentException.class,
                () -> manager.readCsv("../users.csv")
        );
    }

    @Test
    void shouldRejectAbsolutePaths() {
        FileManager manager = new FileManager(temporaryDirectory);

        assertThrows(
                IllegalArgumentException.class,
                () -> manager.readCsv(
                        temporaryDirectory.resolve("users.csv").toString()
                )
        );
    }

    @Test
    void shouldRejectBlankFileName() {
        FileManager manager = new FileManager(temporaryDirectory);

        assertThrows(
                IllegalArgumentException.class,
                () -> manager.readCsv(" ")
        );
    }
}
