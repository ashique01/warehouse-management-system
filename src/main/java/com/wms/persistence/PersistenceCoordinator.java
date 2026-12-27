package com.wms.persistence;

import com.wms.ApplicationContext;
import com.wms.model.attendance.AttendanceRecord;
import com.wms.model.evaluation.Evaluation;
import com.wms.model.inventory.Product;
import com.wms.model.points.PointsTransaction;
import com.wms.model.transaction.StockTransaction;
import com.wms.model.user.User;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Coordinates consistent persistence of all WMS modules.
 *
 * Each save is written to a new snapshot directory. The snapshot
 * becomes current only after it has been successfully reloaded
 * and validated by ApplicationContext.
 */
public final class PersistenceCoordinator {

    private final ApplicationContext applicationContext;
    private final SnapshotManager snapshotManager;

    public PersistenceCoordinator(ApplicationContext applicationContext)
            throws IOException {

        this.applicationContext = Objects.requireNonNull(
                applicationContext,
                "Application context cannot be null."
        );

        this.snapshotManager = new SnapshotManager(
                applicationContext.getDataDirectory()
        );
    }

    /**
     * Saves the current application state as a new validated snapshot.
     *
     * @return the published snapshot directory
     * @throws IOException if persistence or publication fails
     */
    public synchronized Path save() throws IOException {

        /*
         * Capture each service's current state before writing.
         * List.copyOf also ensures the coordinator owns immutable
         * collection snapshots rather than mutable service collections.
         */
        List<User> users = List.copyOf(
                applicationContext.getUserService().getAllUsers()
        );

        List<Product> products = List.copyOf(
                applicationContext.getInventoryService().getAllProducts()
        );

        List<StockTransaction> stockTransactions = List.copyOf(
                applicationContext.getInventoryService().getAllTransactions()
        );

        List<AttendanceRecord> attendanceRecords = List.copyOf(
                applicationContext.getAttendanceService().getAllRecords()
        );

        List<Evaluation> evaluations = List.copyOf(
                applicationContext.getEvaluationService().getAllEvaluations()
        );

        List<PointsTransaction> pointsTransactions = List.copyOf(
                applicationContext.getPointsService().getAllTransactions()
        );

        Path snapshotDirectory =
                snapshotManager.createSnapshotDirectory();

        try {
            writeSnapshot(
                    snapshotDirectory,
                    users,
                    products,
                    stockTransactions,
                    attendanceRecords,
                    evaluations,
                    pointsTransactions
            );

            /*
             * Reconstructing the application validates CSV parsing,
             * record integrity, and cross-module references.
             */
            new ApplicationContext(snapshotDirectory);

            /*
             * CURRENT changes only after the snapshot passes validation.
             */
            snapshotManager.publishSnapshot(snapshotDirectory);

            return snapshotDirectory;

        } catch (IOException | RuntimeException exception) {

            try {
                deleteSnapshotDirectory(snapshotDirectory);
            } catch (IOException cleanupException) {
                exception.addSuppressed(cleanupException);
            }

            throw exception;
        }
    }

    private void writeSnapshot(
            Path snapshotDirectory,
            List<User> users,
            List<Product> products,
            List<StockTransaction> stockTransactions,
            List<AttendanceRecord> attendanceRecords,
            List<Evaluation> evaluations,
            List<PointsTransaction> pointsTransactions
    ) throws IOException {

        FileManager fileManager =
                new FileManager(snapshotDirectory);

        new UserRepository(fileManager).saveAll(users);

        new ProductRepository(fileManager).saveAll(products);

        new StockTransactionRepository(fileManager)
                .saveAll(stockTransactions);

        new AttendanceRepository(fileManager)
                .saveAll(attendanceRecords);

        new EvaluationRepository(fileManager)
                .saveAll(evaluations);

        new PointsRepository(fileManager)
                .saveAll(pointsTransactions);
    }

    private void deleteSnapshotDirectory(Path directory)
            throws IOException {

        if (!Files.exists(directory)) {
            return;
        }

        try (Stream<Path> paths = Files.walk(directory)) {

            for (Path path : paths
                    .sorted(Comparator.reverseOrder())
                    .toList()) {

                Files.deleteIfExists(path);
            }
        }
    }
}