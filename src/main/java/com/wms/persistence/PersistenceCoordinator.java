
package com.wms.persistence;

import com.wms.ApplicationContext;
import com.wms.concurrent.ApplicationLock;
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
    private final ApplicationLock applicationLock;

    public PersistenceCoordinator(ApplicationContext applicationContext)
            throws IOException {

        this.applicationContext = Objects.requireNonNull(
                applicationContext,
                "Application context cannot be null."
        );

        this.applicationLock = applicationContext.getApplicationLock();

        this.snapshotManager = new SnapshotManager(
                applicationContext.getDataDirectory()
        );
    }

    /**
     * Saves the current application state as a new validated snapshot.
     *
     * All module data is captured under one shared read lock.
     * File writing and snapshot validation happen after releasing it.
     *
     * @return the published snapshot directory
     * @throws IOException if persistence or publication fails
     */
    public synchronized Path save() throws IOException {

        /*
         * Capture all module data within one read-lock operation.
         *
         * This prevents concurrent service mutations from producing
         * a snapshot containing inconsistent cross-module state.
         */
        SnapshotData snapshot = applicationLock.read(() ->
                new SnapshotData(
                        List.copyOf(
                                applicationContext.getUserService()
                                        .getAllUsers()
                        ),
                        List.copyOf(
                                applicationContext.getInventoryService()
                                        .getAllProducts()
                        ),
                        List.copyOf(
                                applicationContext.getInventoryService()
                                        .getAllTransactions()
                        ),
                        List.copyOf(
                                applicationContext.getAttendanceService()
                                        .getAllRecords()
                        ),
                        List.copyOf(
                                applicationContext.getEvaluationService()
                                        .getAllEvaluations()
                        ),
                        List.copyOf(
                                applicationContext.getPointsService()
                                        .getAllTransactions()
                        )
                )
        );

        /*
         * The shared read lock has now been released.
         * Normal application operations can continue during disk I/O.
         */
        Path snapshotDirectory =
                snapshotManager.createSnapshotDirectory();

        try {
            writeSnapshot(snapshotDirectory, snapshot);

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
            SnapshotData snapshot
    ) throws IOException {

        FileManager fileManager =
                new FileManager(snapshotDirectory);

        new UserRepository(fileManager)
                .saveAll(snapshot.users());

        new ProductRepository(fileManager)
                .saveAll(snapshot.products());

        new StockTransactionRepository(fileManager)
                .saveAll(snapshot.stockTransactions());

        new AttendanceRepository(fileManager)
                .saveAll(snapshot.attendanceRecords());

        new EvaluationRepository(fileManager)
                .saveAll(snapshot.evaluations());

        new PointsRepository(fileManager)
                .saveAll(snapshot.pointsTransactions());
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

    /**
     * Immutable collection snapshot captured under the shared lock.
     */
    private record SnapshotData(
            List<User> users,
            List<Product> products,
            List<StockTransaction> stockTransactions,
            List<AttendanceRecord> attendanceRecords,
            List<Evaluation> evaluations,
            List<PointsTransaction> pointsTransactions
    ) {
    }
}
