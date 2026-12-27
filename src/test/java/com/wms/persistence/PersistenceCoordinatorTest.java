
package com.wms.persistence;

import com.wms.ApplicationContext;
import com.wms.model.inventory.Product;
import com.wms.model.user.Admin;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class PersistenceCoordinatorTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldSaveEmptyApplicationSnapshot() throws IOException {

        ApplicationContext context =
                new ApplicationContext(tempDir);

        PersistenceCoordinator coordinator =
                new PersistenceCoordinator(context);

        Path snapshot = coordinator.save();

        assertTrue(Files.isDirectory(snapshot));
        assertEquals(
                snapshot,
                new SnapshotManager(tempDir).getCurrentSnapshot()
        );

        assertAll(
                () -> assertTrue(Files.exists(snapshot.resolve("users.csv"))),
                () -> assertTrue(Files.exists(snapshot.resolve("products.csv"))),
                () -> assertTrue(Files.exists(
                        snapshot.resolve("stock_transactions.csv"))),
                () -> assertTrue(Files.exists(snapshot.resolve("attendance.csv"))),
                () -> assertTrue(Files.exists(snapshot.resolve("evaluations.csv"))),
                () -> assertTrue(Files.exists(
                        snapshot.resolve("points_transactions.csv")))
        );
    }

    @Test
    void shouldPersistAndRestoreUsersAndProducts() throws IOException {

        ApplicationContext context =
                new ApplicationContext(tempDir);

        context.getUserService().addUser(
                new Admin("ADM001", "Administrator", "admin@test.com")
        );

        context.getUserService().addUser(
                new WarehouseManager(
                        "MGR001", "Manager", "manager@test.com")
        );

        context.getUserService().addUser(
                new WarehouseStaff(
                        "STF001", "Staff Member", "staff@test.com")
        );

        context.getInventoryService().addProduct(
                new Product(
                        "P001",
                        "Keyboard",
                        "Electronics",
                        new BigDecimal("49.99"),
                        20,
                        5
                )
        );

        PersistenceCoordinator coordinator =
                new PersistenceCoordinator(context);

        Path snapshot = coordinator.save();

        ApplicationContext restored =
                new ApplicationContext(snapshot);

        assertEquals(3, restored.getUserService().getUserCount());

        assertEquals(
                "Staff Member",
                restored.getUserService()
                        .findById("STF001")
                        .getName()
        );

        assertEquals(
                1,
                restored.getInventoryService().getAllProducts().size()
        );

        Product restoredProduct =
                restored.getInventoryService().findProductById("P001");

        assertEquals("Keyboard", restoredProduct.getName());
        assertEquals(20, restoredProduct.getQuantity());
        assertEquals(
                new BigDecimal("49.99"),
                restoredProduct.getUnitPrice()
        );
    }

    @Test
    void shouldRetainPreviousSnapshotAfterSuccessfulSave()
            throws IOException {

        ApplicationContext context =
                new ApplicationContext(tempDir);

        context.getUserService().addUser(
                new Admin("ADM001", "Administrator", "admin@test.com")
        );

        PersistenceCoordinator coordinator =
                new PersistenceCoordinator(context);

        Path firstSnapshot = coordinator.save();

        context.getUserService().addUser(
                new WarehouseStaff(
                        "STF001", "Staff Member", "staff@test.com")
        );

        Path secondSnapshot = coordinator.save();

        SnapshotManager snapshotManager =
                new SnapshotManager(tempDir);

        assertNotEquals(firstSnapshot, secondSnapshot);

        assertEquals(
                secondSnapshot,
                snapshotManager.getCurrentSnapshot()
        );

        assertTrue(Files.isDirectory(firstSnapshot));
        assertTrue(Files.isDirectory(secondSnapshot));

        ApplicationContext restored =
                new ApplicationContext(secondSnapshot);

        assertEquals(2, restored.getUserService().getUserCount());
    }

    @Test
    void shouldPreserveCurrentSnapshotWhenValidationFails()
            throws IOException {

        ApplicationContext context =
                new ApplicationContext(tempDir);

        context.getUserService().addUser(
                new Admin("ADM001", "Administrator", "admin@test.com")
        );

        context.getInventoryService().addProduct(
                new Product(
                        "P001",
                        "Keyboard",
                        "Electronics",
                        new BigDecimal("49.99"),
                        20,
                        5
                )
        );

        PersistenceCoordinator coordinator =
                new PersistenceCoordinator(context);

        Path validSnapshot = coordinator.save();

        /*
         * InventoryService does not validate the performer reference.
         * ApplicationContext must reject it during snapshot validation.
         */
        context.getInventoryService().receiveStock(
                "P001",
                5,
                "UNKNOWN_USER",
                "Invalid reference test"
        );

        assertThrows(
                IllegalStateException.class,
                coordinator::save
        );

        SnapshotManager snapshotManager =
                new SnapshotManager(tempDir);

        assertEquals(
                validSnapshot,
                snapshotManager.getCurrentSnapshot()
        );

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
}
