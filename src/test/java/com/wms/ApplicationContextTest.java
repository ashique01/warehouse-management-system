
package com.wms;

import com.wms.concurrent.ApplicationLock;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.wms.persistence.FileManager;
import com.wms.persistence.SnapshotManager;
import com.wms.model.user.Admin;
import com.wms.persistence.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ApplicationContextTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldStartWithEmptyDataDirectory() throws IOException {
        ApplicationContext context = new ApplicationContext(tempDir);

        assertNotNull(context);
        assertEquals(tempDir, context.getDataDirectory());

        assertEquals(0, context.getUserService().getUserCount());

        assertEquals(0, context.getInventoryService().getProductCount());
        assertEquals(0, context.getInventoryService().getTransactionCount());

        assertEquals(0, context.getAttendanceService().getRecordCount());
        assertEquals(0, context.getEvaluationService().getEvaluationCount());
        assertEquals(0, context.getPointsService().getTransactionCount());
    }

    @Test
    void shouldRestoreCompleteDataset() throws IOException {
        FileManager fileManager = new FileManager(tempDir);

        // 1. Users
        writeCsv(fileManager, "users.csv",
                List.of("id", "name", "email", "role", "active"),
                List.of(
                        List.of("ADM001", "Administrator", "admin@wms.local",
                                "ADMIN", "true"),
                        List.of("MGR001", "Warehouse Manager", "manager@wms.local",
                                "MANAGER", "true"),
                        List.of("STF001", "Warehouse Staff", "staff@wms.local",
                                "STAFF", "true")));

        // 2. Products
        writeCsv(fileManager, "products.csv",
                List.of("id", "name", "category", "unit_price",
                        "quantity", "reorder_level", "active"),
                List.of(
                        List.of("PRD001", "Safety Gloves", "Safety",
                                "12.50", "20", "5", "true")));

        // 3. Stock transactions
        writeCsv(fileManager, "stock_transactions.csv",
                List.of("transaction_id", "product_id", "type",
                        "quantity", "timestamp", "performed_by_user_id",
                        "reference"),
                List.of(
                        List.of("STK001", "PRD001", "RECEIPT", "5",
                                "2026-12-21T10:00:00Z", "MGR001",
                                "Initial stock receipt")));

        // 4. Attendance
        writeCsv(fileManager, "attendance.csv",
                List.of("record_id", "employee_id", "attendance_date",
                        "status", "recorded_by_user_id", "notes"),
                List.of(
                        List.of("ATT001", "STF001", "2026-12-21",
                                "PRESENT", "MGR001", "On time")));

        // 5. Weekly evaluation
        writeCsv(fileManager, "evaluations.csv",
                List.of("evaluation_id", "employee_id", "week_start",
                        "week_end", "performance_score",
                        "productivity_score", "attendance_score",
                        "final_score", "evaluated_by_user_id",
                        "created_at", "status", "reviewed_by_user_id",
                        "reviewed_at", "review_comment"),
                List.of(
                        List.of("EVAL001", "STF001", "2026-12-21", "2026-12-27",
                                "80.00", "90.00", "100.00", "88.50",
                                "MGR001", "2026-12-28T00:00:00Z",
                                "APPROVED", "MGR001",
                                "2026-12-28T00:10:00Z", "Good performance")));

        // 6. Points transaction
        writeCsv(fileManager, "points_transactions.csv",
                List.of("transaction_id", "employee_id", "type",
                        "points", "reason", "created_by_user_id",
                        "created_at", "status", "reviewed_by_user_id",
                        "reviewed_at", "review_comment"),
                List.of(
                        List.of("PTS001", "STF001", "REWARD", "10",
                                "Excellent work", "MGR001",
                                "2026-12-28T00:00:00Z", "APPROVED",
                                "MGR001", "2026-12-28T00:10:00Z",
                                "Approved by manager")));

        // Start application and restore all modules.
        ApplicationContext context = new ApplicationContext(tempDir);

        assertEquals(3, context.getUserService().getUserCount());

        assertEquals(1, context.getInventoryService().getProductCount());
        assertEquals(1, context.getInventoryService().getTransactionCount());

        assertEquals(1, context.getAttendanceService().getRecordCount());
        assertEquals(1, context.getEvaluationService().getEvaluationCount());
        assertEquals(1, context.getPointsService().getTransactionCount());
        // Verify restored user
        assertEquals("Warehouse Staff",
                context.getUserService().findById("STF001").getName());

        // Verify restored product
        var product = context.getInventoryService().findProductById("PRD001");

        assertEquals("Safety Gloves", product.getName());
        assertEquals("Safety", product.getCategory());
        assertEquals(20, product.getQuantity());
        assertEquals(0, new java.math.BigDecimal("12.50")
                .compareTo(product.getUnitPrice()));

        // Verify restored attendance
        var attendance = context.getAttendanceService()
                .findAttendance("STF001", java.time.LocalDate.parse("2026-12-21"));

        assertEquals("STF001", attendance.getEmployeeId());
        assertEquals("PRESENT", attendance.getStatus().name());

        // Verify restored evaluation
        var evaluation = context.getEvaluationService().findById("EVAL001");

        assertEquals("STF001", evaluation.getEmployeeId());
        assertEquals("APPROVED", evaluation.getStatus().name());
        assertEquals(0, new java.math.BigDecimal("88.50")
                .compareTo(evaluation.getFinalScore()));

        // Verify restored points transaction and calculated balance
        assertEquals(10, context.getPointsService().getEmployeeBalance("STF001"));

        var pointsTransaction = context.getPointsService().findTransaction("PTS001");

        assertEquals("REWARD", pointsTransaction.getType());
        assertEquals("APPROVED", pointsTransaction.getStatus().name());
    }

    private void writeCsv(
            FileManager fileManager,
            String fileName,
            List<String> header,
            List<List<String>> rows) throws IOException {
        List<List<String>> csvRows = new ArrayList<>();
        csvRows.add(header);
        csvRows.addAll(rows);

        fileManager.writeCsv(fileName, csvRows);
    }

    @Test
    void shouldRejectAttendanceForUnknownEmployee() throws IOException {
        FileManager fileManager = new FileManager(tempDir);

        writeCsv(fileManager, "users.csv",
                List.of("id", "name", "email", "role", "active"),
                List.of(
                        List.of("MGR001", "Manager", "manager@wms.local",
                                "MANAGER", "true")));

        writeCsv(fileManager, "attendance.csv",
                List.of("record_id", "employee_id", "attendance_date",
                        "status", "recorded_by_user_id", "notes"),
                List.of(
                        List.of("ATT001", "STF999", "2026-12-21",
                                "PRESENT", "MGR001", "On time")));

        assertThrows(
                IllegalStateException.class,
                () -> new ApplicationContext(tempDir));
    }

    @Test
    void shouldAllowAttendanceRecordedByAdmin() throws IOException {
        FileManager fileManager = new FileManager(tempDir);

        writeCsv(fileManager, "users.csv",
                List.of("id", "name", "email", "role", "active"),
                List.of(
                        List.of("ADM001", "Administrator", "admin@wms.local",
                                "ADMIN", "true"),
                        List.of("STF001", "Staff", "staff@wms.local",
                                "STAFF", "true")));

        writeCsv(fileManager, "attendance.csv",
                List.of("record_id", "employee_id", "attendance_date",
                        "status", "recorded_by_user_id", "notes"),
                List.of(
                        List.of("ATT001", "STF001", "2026-12-21",
                                "PRESENT", "ADM001", "On time")));

        ApplicationContext context = new ApplicationContext(tempDir);

        assertEquals(1, context.getAttendanceService().getRecordCount());
    }

    @Test
    void shouldRejectEvaluationForUnknownEmployee() throws IOException {
        FileManager fileManager = new FileManager(tempDir);

        writeCsv(fileManager, "users.csv",
                List.of("id", "name", "email", "role", "active"),
                List.of(
                        List.of("MGR001", "Manager", "manager@wms.local",
                                "MANAGER", "true")));

        writeCsv(fileManager, "evaluations.csv",
                List.of("evaluation_id", "employee_id", "week_start",
                        "week_end", "performance_score",
                        "productivity_score", "attendance_score",
                        "final_score", "evaluated_by_user_id",
                        "created_at", "status", "reviewed_by_user_id",
                        "reviewed_at", "review_comment"),
                List.of(
                        List.of("EVAL001", "STF999", "2026-12-21",
                                "2026-12-27", "80.00", "90.00",
                                "100.00", "88.50", "MGR001",
                                "2026-12-28T00:00:00Z", "PENDING_REVIEW",
                                "", "", "")));

        assertThrows(
                IllegalStateException.class,
                () -> new ApplicationContext(tempDir));
    }

    @Test
    void shouldRejectPointsTransactionCreatedByNonManager()
            throws IOException {
        FileManager fileManager = new FileManager(tempDir);

        writeCsv(fileManager, "users.csv",
                List.of("id", "name", "email", "role", "active"),
                List.of(
                        List.of("STF001", "Staff", "staff@wms.local",
                                "STAFF", "true")));

        writeCsv(fileManager, "points_transactions.csv",
                List.of("transaction_id", "employee_id", "type",
                        "points", "reason", "created_by_user_id",
                        "created_at", "status", "reviewed_by_user_id",
                        "reviewed_at", "review_comment"),
                List.of(
                        List.of("PTS001", "STF001", "REWARD", "10",
                                "Good work", "STF001",
                                "2026-12-28T00:00:00Z", "PENDING_APPROVAL",
                                "", "", "")));

        assertThrows(
                IllegalStateException.class,
                () -> new ApplicationContext(tempDir));
    }

    @Test
    void shouldRejectStockTransactionForUnknownProduct()
            throws IOException {
        FileManager fileManager = new FileManager(tempDir);

        writeCsv(fileManager, "users.csv",
                List.of("id", "name", "email", "role", "active"),
                List.of(
                        List.of("MGR001", "Manager", "manager@wms.local",
                                "MANAGER", "true")));

        writeCsv(fileManager, "stock_transactions.csv",
                List.of("transaction_id", "product_id", "type",
                        "quantity", "timestamp", "performed_by_user_id",
                        "reference"),
                List.of(
                        List.of("STK001", "PRD999", "RECEIPT", "5",
                                "2026-12-21T10:00:00Z", "MGR001",
                                "Unknown product")));

        assertThrows(
                IllegalStateException.class,
                () -> new ApplicationContext(tempDir));
    }

    @Test
    void shouldRejectMalformedCsvDuringStartup() throws IOException {
        Path usersFile = tempDir.resolve("users.csv");

        Files.writeString(
                usersFile,
                "id,name,email,role,active\n"
                        + "ADM001,\"Ashique Murad,ashique@example.com,ADMIN,true\n");

        assertThrows(
                IllegalArgumentException.class,
                () -> new ApplicationContext(tempDir));
    }

    @Test
    void shouldLoadPublishedSnapshotInsteadOfLegacyRootFiles()
            throws IOException {

        Path root = tempDir.resolve("wms-data");
        Path snapshotDirectory;

        FileManager rootManager = new FileManager(root);

        // Legacy root data contains an older administrator.
        new UserRepository(rootManager).saveAll(
                List.of(new Admin(
                        "OLD001",
                        "Legacy Administrator",
                        "old@wms.local")));

        SnapshotManager snapshotManager = new SnapshotManager(root);
        snapshotDirectory = snapshotManager.createSnapshotDirectory();

        FileManager snapshotFileManager = new FileManager(snapshotDirectory);

        // The published snapshot contains the current administrator.
        new UserRepository(snapshotFileManager).saveAll(
                List.of(new Admin(
                        "NEW001",
                        "Current Administrator",
                        "new@wms.local")));

        snapshotManager.publishSnapshot(snapshotDirectory);

        ApplicationContext context = new ApplicationContext(root);

        assertEquals(root.toAbsolutePath().normalize(),
                context.getDataDirectory());

        assertNotNull(context.getUserService().findById("NEW001"));
        assertThrows(
                java.util.NoSuchElementException.class,
                () -> context.getUserService().findById("OLD001"));
    }

    @Test
    void shouldRejectInvalidCurrentManifestInsteadOfUsingLegacyData()
            throws IOException {

        FileManager fileManager = new FileManager(tempDir);

        new UserRepository(fileManager).saveAll(
                List.of(new Admin(
                        "ADM001",
                        "Legacy Administrator",
                        "admin@wms.local")));

        Files.writeString(
                tempDir.resolve("CURRENT"),
                "invalid-snapshot-reference");

        assertThrows(
                IllegalStateException.class,
                () -> new ApplicationContext(tempDir));
    }

    @Test
    void shouldRejectCurrentManifestReferencingMissingSnapshot()
            throws IOException {

        SnapshotManager snapshotManager = new SnapshotManager(tempDir);

        Files.writeString(
                tempDir.resolve("CURRENT"),
                "snapshot-12345678-1234-1234-1234-123456789abc");

        assertThrows(
                IllegalStateException.class,
                snapshotManager::getCurrentSnapshot);
    }

    @Test
    void shouldShareApplicationLockAcrossAllServices() throws Exception {
        ApplicationContext context = new ApplicationContext(tempDir);

        ApplicationLock lock = context.getApplicationLock();

        CountDownLatch started = new CountDownLatch(5);
        CountDownLatch completed = new CountDownLatch(5);

        ExecutorService executor = Executors.newFixedThreadPool(5);
        List<Future<?>> futures = new ArrayList<>();

        List<Runnable> serviceReads = List.of(
                () -> context.getUserService().getUserCount(),
                () -> context.getInventoryService().getProductCount(),
                () -> context.getAttendanceService().getRecordCount(),
                () -> context.getEvaluationService().getEvaluationCount(),
                () -> context.getPointsService().getTransactionCount());

        try {
            lock.write(() -> {
                for (Runnable serviceRead : serviceReads) {
                    futures.add(executor.submit(() -> {
                        started.countDown();

                        serviceRead.run();

                        completed.countDown();
                    }));
                }

                // Ensure all five threads have started.
                assertTrue(
                        await(started, 3, TimeUnit.SECONDS),
                        "All service reader threads should start");

                // None should finish while the shared write lock is held.
                assertFalse(
                        await(completed, 150, TimeUnit.MILLISECONDS),
                        "Service reads should block while the shared write lock is held");

                return null;
            });

            // Once the write lock is released, all five reads should complete.
            assertTrue(
                    await(completed, 3, TimeUnit.SECONDS),
                    "All service reads should complete after releasing the lock");

            for (Future<?> future : futures) {
                future.get(3, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }
    }

    private boolean await(
            CountDownLatch latch,
            long timeout,
            TimeUnit unit) {

        try {
            return latch.await(timeout, unit);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            fail("Test thread was interrupted while waiting for a latch");
            return false;
        }
    }

    @Test
    void shouldRejectStockReceiptPerformedByWarehouseStaff()
            throws IOException {

        FileManager fileManager = new FileManager(tempDir);

        writeCsv(fileManager, "users.csv",
                List.of("id", "name", "email", "role", "active"),
                List.of(
                        List.of("STF001", "Staff", "staff@wms.local",
                                "STAFF", "true")));

        writeCsv(fileManager, "products.csv",
                List.of("id", "name", "category", "unit_price",
                        "quantity", "reorder_level", "active"),
                List.of(
                        List.of("PRD001", "Safety Gloves", "Safety",
                                "12.50", "20", "5", "true")));

        writeCsv(fileManager, "stock_transactions.csv",
                List.of("transaction_id", "product_id", "type",
                        "quantity", "timestamp", "performed_by_user_id",
                        "reference"),
                List.of(
                        List.of("STK001", "PRD001", "RECEIPT", "5",
                                "2026-12-21T10:00:00Z", "STF001",
                                "Unauthorized receipt")));

        assertThrows(
                IllegalStateException.class,
                () -> new ApplicationContext(tempDir));
    }

    @Test
    void shouldAcceptStockIssuePerformedByWarehouseStaff()
            throws IOException {

        FileManager fileManager = new FileManager(tempDir);

        writeCsv(fileManager, "users.csv",
                List.of("id", "name", "email", "role", "active"),
                List.of(
                        List.of("STF001", "Staff", "staff@wms.local",
                                "STAFF", "true")));

        writeCsv(fileManager, "products.csv",
                List.of("id", "name", "category", "unit_price",
                        "quantity", "reorder_level", "active"),
                List.of(
                        List.of("PRD001", "Safety Gloves", "Safety",
                                "12.50", "20", "5", "true")));

        writeCsv(fileManager, "stock_transactions.csv",
                List.of("transaction_id", "product_id", "type",
                        "quantity", "timestamp", "performed_by_user_id",
                        "reference"),
                List.of(
                        List.of("STK001", "PRD001", "ISSUE", "5",
                                "2026-12-21T10:00:00Z", "STF001",
                                "Department issue")));

        ApplicationContext context = new ApplicationContext(tempDir);

        assertEquals(1, context.getInventoryService().getTransactionCount());

        assertEquals(
                "ISSUE",
                context.getInventoryService().getAllTransactions()
                        .get(0).getTransactionType());
    }
    @Test
void shouldAcceptHistoricalStockReceiptFromInactiveManager()
        throws IOException {

    FileManager fileManager = new FileManager(tempDir);

    writeCsv(fileManager, "users.csv",
            List.of("id", "name", "email", "role", "active"),
            List.of(
                    List.of("MGR001", "Manager", "manager@wms.local",
                            "MANAGER", "false")));

    writeCsv(fileManager, "products.csv",
            List.of("id", "name", "category", "unit_price",
                    "quantity", "reorder_level", "active"),
            List.of(
                    List.of("PRD001", "Safety Gloves", "Safety",
                            "12.50", "20", "5", "true")));

    writeCsv(fileManager, "stock_transactions.csv",
            List.of("transaction_id", "product_id", "type",
                    "quantity", "timestamp", "performed_by_user_id",
                    "reference"),
            List.of(
                    List.of("STK001", "PRD001", "RECEIPT", "5",
                            "2026-12-21T10:00:00Z", "MGR001",
                            "Historical receipt")));

    ApplicationContext context = new ApplicationContext(tempDir);

    assertEquals(1, context.getInventoryService().getTransactionCount());

    assertFalse(context.getUserService().findById("MGR001").isActive());
}

}
