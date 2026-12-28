
package com.wms.persistence;

import com.wms.ApplicationContext;
import com.wms.model.inventory.Product;
import com.wms.model.user.Admin;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;
import com.wms.model.transaction.StockReceipt;
import com.wms.model.transaction.StockTransaction;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import java.time.Instant;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;

class PersistenceCoordinatorTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldSaveEmptyApplicationSnapshot() throws IOException {

        ApplicationContext context = new ApplicationContext(tempDir);

        PersistenceCoordinator coordinator = new PersistenceCoordinator(context);

        Path snapshot = coordinator.save();

        assertTrue(Files.isDirectory(snapshot));
        assertEquals(
                snapshot,
                new SnapshotManager(tempDir).getCurrentSnapshot());

        assertAll(
                () -> assertTrue(Files.exists(snapshot.resolve("users.csv"))),
                () -> assertTrue(Files.exists(snapshot.resolve("products.csv"))),
                () -> assertTrue(Files.exists(
                        snapshot.resolve("stock_transactions.csv"))),
                () -> assertTrue(Files.exists(snapshot.resolve("attendance.csv"))),
                () -> assertTrue(Files.exists(snapshot.resolve("evaluations.csv"))),
                () -> assertTrue(Files.exists(
                        snapshot.resolve("points_transactions.csv"))));
    }

    @Test
    void shouldPersistAndRestoreUsersAndProducts() throws IOException {

        ApplicationContext context = new ApplicationContext(tempDir);

        context.getUserService().addUser(
                new Admin("ADM001", "Administrator", "admin@test.com"));

        context.getUserService().addUser(
                new WarehouseManager(
                        "MGR001", "Manager", "manager@test.com"));

        context.getUserService().addUser(
                new WarehouseStaff(
                        "STF001", "Staff Member", "staff@test.com"));

        context.getInventoryService().addProduct(
                new Product(
                        "P001",
                        "Keyboard",
                        "Electronics",
                        new BigDecimal("49.99"),
                        20,
                        5));

        PersistenceCoordinator coordinator = new PersistenceCoordinator(context);

        Path snapshot = coordinator.save();

        ApplicationContext restored = new ApplicationContext(snapshot);

        assertEquals(3, restored.getUserService().getUserCount());

        assertEquals(
                "Staff Member",
                restored.getUserService()
                        .findById("STF001")
                        .getName());

        assertEquals(
                1,
                restored.getInventoryService().getAllProducts().size());

        Product restoredProduct = restored.getInventoryService().findProductById("P001");

        assertEquals("Keyboard", restoredProduct.getName());
        assertEquals(20, restoredProduct.getQuantity());
        assertEquals(
                new BigDecimal("49.99"),
                restoredProduct.getUnitPrice());
    }

    @Test
    void shouldRetainPreviousSnapshotAfterSuccessfulSave()
            throws IOException {

        ApplicationContext context = new ApplicationContext(tempDir);

        context.getUserService().addUser(
                new Admin("ADM001", "Administrator", "admin@test.com"));

        PersistenceCoordinator coordinator = new PersistenceCoordinator(context);

        Path firstSnapshot = coordinator.save();

        context.getUserService().addUser(
                new WarehouseStaff(
                        "STF001", "Staff Member", "staff@test.com"));

        Path secondSnapshot = coordinator.save();

        SnapshotManager snapshotManager = new SnapshotManager(tempDir);

        assertNotEquals(firstSnapshot, secondSnapshot);

        assertEquals(
                secondSnapshot,
                snapshotManager.getCurrentSnapshot());

        assertTrue(Files.isDirectory(firstSnapshot));
        assertTrue(Files.isDirectory(secondSnapshot));

        ApplicationContext restored = new ApplicationContext(secondSnapshot);

        assertEquals(2, restored.getUserService().getUserCount());
    }

    @Test
    void shouldPreserveCurrentSnapshotWhenValidationFails()
            throws IOException {

        ApplicationContext context = new ApplicationContext(tempDir);

        context.getUserService().addUser(
                new Admin("ADM001", "Administrator", "admin@test.com"));

        context.getUserService().addUser(
                new WarehouseManager(
                        "MGR001", "Manager", "manager@test.com"));

        PersistenceCoordinator coordinator = new PersistenceCoordinator(context);

        Path validSnapshot = coordinator.save();

        /*
         * Restore an intentionally invalid historical transaction.
         * Its performer does not exist in the user repository.
         */
        Product product = new Product(
                "P001",
                "Keyboard",
                "Electronics",
                new BigDecimal("49.99"),
                20,
                5);

        StockTransaction invalidTransaction = new StockReceipt(
                "TXN001",
                "P001",
                5,
                Instant.now(),
                "UNKNOWN_USER",
                "Invalid reference test");

        context.getInventoryService().restoreInventory(
                List.of(product),
                List.of(invalidTransaction));

        assertThrows(
                IllegalStateException.class,
                coordinator::save);

        SnapshotManager snapshotManager = new SnapshotManager(tempDir);

        assertEquals(
                validSnapshot,
                snapshotManager.getCurrentSnapshot());

        assertTrue(Files.isDirectory(validSnapshot));

        /*
         * Failed staging snapshots should be removed.
         * Only the previously published snapshot should remain.
         */
        try (Stream<Path> snapshots = Files.list(
                snapshotManager.getSnapshotsDirectory())) {

            assertEquals(1, snapshots.count());
        }
    }

    @Test
    void shouldIgnoreIncompleteSnapshotAndRestoreCurrentSnapshot()
            throws IOException {

        ApplicationContext context = new ApplicationContext(tempDir);

        context.getUserService().addUser(
                new Admin("ADM001", "Administrator", "admin@test.com"));

        context.getInventoryService().addProduct(
                new Product(
                        "P001",
                        "Keyboard",
                        "Electronics",
                        new BigDecimal("49.99"),
                        20,
                        5));

        PersistenceCoordinator coordinator = new PersistenceCoordinator(context);

        Path validSnapshot = coordinator.save();

        SnapshotManager snapshotManager = new SnapshotManager(tempDir);

        // Simulate an incomplete snapshot left by an interrupted save.
        Path incompleteSnapshot = Files.createDirectory(
                snapshotManager.getSnapshotsDirectory().resolve(
                        "snapshot-" + java.util.UUID.randomUUID()));

        Files.writeString(
                incompleteSnapshot.resolve("users.csv"),
                "INVALID,CORRUPTED,DATA");

        // CURRENT must continue pointing to the valid snapshot.
        assertEquals(
                validSnapshot,
                snapshotManager.getCurrentSnapshot());

        // Normal application restoration must ignore the orphan directory.
        ApplicationContext restored = new ApplicationContext(tempDir);

        assertEquals(1, restored.getUserService().getUserCount());

        assertEquals(
                20,
                restored.getInventoryService()
                        .findProductById("P001")
                        .getQuantity());

        assertTrue(Files.isDirectory(incompleteSnapshot));
    }

    @Test
    void shouldCaptureConsistentSnapshotDuringConcurrentModification()
            throws Exception {

        ApplicationContext context = new ApplicationContext(tempDir);

        context.getUserService().addUser(
                new Admin("ADM001", "Administrator", "admin@test.com"));

        context.getInventoryService().addProduct(
                new Product(
                        "P001",
                        "Keyboard",
                        "Electronics",
                        new BigDecimal("49.99"),
                        20,
                        5));

        PersistenceCoordinator coordinator = new PersistenceCoordinator(context);

        ExecutorService executor = Executors.newSingleThreadExecutor();
        CountDownLatch saveStarted = new CountDownLatch(1);

        try {
            Future<Path> saveFuture = context.getApplicationLock().write(() -> {
                Future<Path> future = executor.submit(() -> {
                    saveStarted.countDown();
                    return coordinator.save();
                });

                try {
                    assertTrue(
                            saveStarted.await(3, TimeUnit.SECONDS),
                            "Save operation should start.");

                    assertThrows(
                            TimeoutException.class,
                            () -> future.get(150, TimeUnit.MILLISECONDS),
                            "Snapshot save must wait while a write operation is active.");

                    // Both changes occur while the shared write lock is held.
                    context.getUserService().addUser(
                            new WarehouseManager(
                                    "MGR001",
                                    "Warehouse Manager",
                                    "manager@test.com"));

                    context.getInventoryService().receiveStock(
                            "P001",
                            10,
                            "MGR001",
                            "Concurrent snapshot consistency test");

                } catch (Exception exception) {
                    future.cancel(true);
                    throw new RuntimeException(exception);
                }

                return future;
            });

            Path snapshot = saveFuture.get(10, TimeUnit.SECONDS);

            ApplicationContext restored = new ApplicationContext(snapshot);

            assertNotNull(restored.getUserService().findById("MGR001"));

            assertEquals(
                    30,
                    restored.getInventoryService()
                            .findProductById("P001")
                            .getQuantity());

            assertEquals(
                    1,
                    restored.getInventoryService().getTransactionCount());

            assertEquals(
                    "MGR001",
                    restored.getInventoryService()
                            .getAllTransactions()
                            .get(0)
                            .getPerformedByUserId());

        } finally {
            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(5, TimeUnit.SECONDS),
                    "Snapshot worker should terminate.");
        }
    }

}
