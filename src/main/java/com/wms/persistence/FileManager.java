
package com.wms.persistence;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class FileManager {

    private final Path dataDirectory;

    public FileManager(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(
                dataDirectory,
                "Data directory cannot be null."
        ).toAbsolutePath().normalize();
    }

    public Path getDataDirectory() {
        return dataDirectory;
    }

    /**
     * Reads a CSV file.
     * Returns an empty list when the file does not exist.
     */
    public List<List<String>> readCsv(String fileName)
            throws IOException {

        Path file = resolveFile(fileName);

        if (!Files.exists(file)) {
            return List.of();
        }

        String content = Files.readString(
                file,
                StandardCharsets.UTF_8
        );

        return CsvUtils.parse(content);
    }

    /**
     * Writes CSV records using a temporary file followed by a move.
     */
    public void writeCsv(
            String fileName,
            List<List<String>> records
    ) throws IOException {

        Objects.requireNonNull(
                records,
                "Records cannot be null."
        );

        Path file = resolveFile(fileName);

        Files.createDirectories(dataDirectory);

        StringBuilder content = new StringBuilder();

        for (List<String> record : records) {
            content.append(CsvUtils.encodeRow(record))
                    .append(System.lineSeparator());
        }

        Path temporaryFile = Files.createTempFile(
                dataDirectory,
                file.getFileName().toString(),
                ".tmp"
        );

        try {
            Files.writeString(
                    temporaryFile,
                    content.toString(),
                    StandardCharsets.UTF_8
            );

            try {
                Files.move(
                        temporaryFile,
                        file,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE
                );
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(
                        temporaryFile,
                        file,
                        StandardCopyOption.REPLACE_EXISTING
                );
            }
        } finally {
            Files.deleteIfExists(temporaryFile);
        }
    }

    private Path resolveFile(String fileName) {
        Objects.requireNonNull(
                fileName,
                "File name cannot be null."
        );

        if (fileName.isBlank()) {
            throw new IllegalArgumentException(
                    "File name cannot be empty."
            );
        }

        Path suppliedPath = Path.of(fileName);

        if (suppliedPath.isAbsolute()
                || suppliedPath.getNameCount() != 1
                || fileName.equals(".")
                || fileName.equals("..")) {
            throw new IllegalArgumentException(
                    "Only a file name inside the data directory is allowed."
            );
        }

        Path resolved = dataDirectory.resolve(suppliedPath).normalize();

        if (!resolved.getParent().equals(dataDirectory)) {
            throw new IllegalArgumentException(
                    "Invalid data file path."
            );
        }

        return resolved;
    }
}
