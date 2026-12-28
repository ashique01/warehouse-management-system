
package com.wms.service;

import com.wms.concurrent.ApplicationLock;
import com.wms.model.attendance.AttendanceStatus;
import com.wms.model.evaluation.Evaluation;
import com.wms.model.inventory.Product;
import com.wms.model.user.Admin;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import java.util.NoSuchElementException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class UserManagementServiceTest {

    private ApplicationLock applicationLock;

    private UserService userService;
    private InventoryService inventoryService;
    private AttendanceService attendanceService;
    private EvaluationService evaluationService;
    private PointsService pointsService;
    private UserManagementService userManagementService;

    private final LocalDate monday = LocalDate.of(2026, 12, 21);

    @BeforeEach
    void setUp() {

        applicationLock = new ApplicationLock();

        userService = new UserService(applicationLock);

        userService.addUser(
                new Admin("ADM001", "Administrator", "admin@test.com"));

        userService.addUser(
                new WarehouseManager("MGR001", "Manager", "manager@test.com"));

        userService.addUser(
                new WarehouseManager("MGR002", "Second Manager", "manager2@test.com"));

        userService.addUser(
                new WarehouseStaff("STF001", "Employee", "employee@test.com"));

        userService.addUser(
                new WarehouseStaff("STF002", "Unused Employee", "unused@test.com"));

        inventoryService = new InventoryService(
                userService, applicationLock);

        attendanceService = new AttendanceService(applicationLock);

        evaluationService = new EvaluationService(
                attendanceService, applicationLock);

        pointsService = new PointsService(
                userService, applicationLock);

        userManagementService = new UserManagementService(
                userService,
                inventoryService,
                attendanceService,
                evaluationService,
                pointsService,
                applicationLock);
    }

    @Test
    void shouldRejectDifferentApplicationLock() {
        ApplicationLock differentLock = new ApplicationLock();

        assertThrows(
                IllegalArgumentException.class,
                () -> new UserManagementService(
                        userService,
                        inventoryService,
                        attendanceService,
                        evaluationService,
                        pointsService,
                        differentLock));
    }

    private void addProduct() {
        inventoryService.addProduct(
                new Product(
                        "P001",
                        "Keyboard",
                        "Electronics",
                        new BigDecimal("49.99"),
                        20,
                        5));
    }

    private Evaluation createEvaluation() {

        attendanceService.recordAttendance(
                "STF001",
                monday,
                AttendanceStatus.PRESENT,
                "MGR001",
                "");

        return evaluationService.createEvaluation(
                userService.findById("STF001"),
                monday,
                new BigDecimal("85"),
                new BigDecimal("90"),
                userService.findById("MGR001"));
    }

    @Test
    void shouldDeleteUserWithoutHistoricalReferences() {

        assertDoesNotThrow(
                () -> userManagementService.deleteUser("STF002"));

        assertThrows(
                java.util.NoSuchElementException.class,
                () -> userService.findById("STF002"));
    }

    @Test
    void shouldPreventDeletingUserWhileConcurrentStockReceiptReferencesThem()
            throws Exception {

        addProduct();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch workersReady = new CountDownLatch(2);
        CountDownLatch startSignal = new CountDownLatch(1);

        try {
            Future<String> receiptResult = executor.submit(() -> {
                workersReady.countDown();

                if (!startSignal.await(3, TimeUnit.SECONDS)) {
                    throw new IllegalStateException(
                            "Receipt worker timed out waiting to start.");
                }

                try {
                    inventoryService.receiveStock(
                            "P001",
                            5,
                            "MGR002",
                            "Concurrent deletion test");

                    return "RECEIPT_CREATED";

                } catch (NoSuchElementException exception) {
                    return "USER_ALREADY_DELETED";
                }
            });

            Future<String> deletionResult = executor.submit(() -> {
                workersReady.countDown();

                if (!startSignal.await(3, TimeUnit.SECONDS)) {
                    throw new IllegalStateException(
                            "Deletion worker timed out waiting to start.");
                }

                try {
                    userManagementService.deleteUser("MGR002");

                    return "USER_DELETED";

                } catch (IllegalStateException exception) {
                    return "DELETION_BLOCKED";
                }
            });

            assertTrue(
                    workersReady.await(3, TimeUnit.SECONDS),
                    "Both workers should be ready before starting.");

            startSignal.countDown();

            String receiptOutcome = receiptResult.get(5, TimeUnit.SECONDS);
            String deletionOutcome = deletionResult.get(5, TimeUnit.SECONDS);

            if ("RECEIPT_CREATED".equals(receiptOutcome)) {

                assertEquals("DELETION_BLOCKED", deletionOutcome);

                assertNotNull(userService.findById("MGR002"));

                assertEquals(25, inventoryService.findProductById("P001")
                        .getQuantity());

                assertEquals(1, inventoryService.getTransactionCount());

                assertTrue(inventoryService.getAllTransactions().stream()
                        .anyMatch(transaction -> transaction.getPerformedByUserId().equals("MGR002")));

            } else {

                assertEquals("USER_ALREADY_DELETED", receiptOutcome);
                assertEquals("USER_DELETED", deletionOutcome);

                assertThrows(
                        NoSuchElementException.class,
                        () -> userService.findById("MGR002"));

                assertEquals(20, inventoryService.findProductById("P001")
                        .getQuantity());

                assertEquals(0, inventoryService.getTransactionCount());
            }

        } finally {
            startSignal.countDown();
            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(5, TimeUnit.SECONDS),
                    "Concurrency test workers should terminate.");
        }
    }

    @Test
    void shouldRejectDeletingUserReferencedByStockTransaction() {

        addProduct();

        inventoryService.receiveStock(
                "P001",
                5,
                "MGR001",
                "Test receipt");

        assertThrows(
                IllegalStateException.class,
                () -> userManagementService.deleteUser("MGR001"));

        assertNotNull(userService.findById("MGR001"));
    }

    @Test
    void shouldRejectDeletingEmployeeReferencedByAttendance() {

        attendanceService.recordAttendance(
                "STF001",
                monday,
                AttendanceStatus.PRESENT,
                "MGR001",
                "");

        assertThrows(
                IllegalStateException.class,
                () -> userManagementService.deleteUser("STF001"));

        assertNotNull(userService.findById("STF001"));
    }

    @Test
    void shouldRejectDeletingRecorderReferencedByAttendance() {

        attendanceService.recordAttendance(
                "STF001",
                monday,
                AttendanceStatus.PRESENT,
                "MGR001",
                "");

        assertThrows(
                IllegalStateException.class,
                () -> userManagementService.deleteUser("MGR001"));

        assertNotNull(userService.findById("MGR001"));
    }

    @Test
    void shouldRejectDeletingEmployeeReferencedByEvaluation() {

        createEvaluation();

        assertThrows(
                IllegalStateException.class,
                () -> userManagementService.deleteUser("STF001"));

        assertNotNull(userService.findById("STF001"));
    }

    @Test
    void shouldRejectDeletingEvaluatorReferencedByEvaluation() {

        createEvaluation();

        assertThrows(
                IllegalStateException.class,
                () -> userManagementService.deleteUser("MGR001"));

        assertNotNull(userService.findById("MGR001"));
    }

    @Test
    void shouldRejectDeletingEmployeeReferencedByPointsTransaction() {

        pointsService.createReward(
                "STF001",
                50,
                "Good performance",
                "MGR001");

        assertThrows(
                IllegalStateException.class,
                () -> userManagementService.deleteUser("STF001"));

        assertNotNull(userService.findById("STF001"));
    }

    @Test
    void shouldRejectDeletingCreatorReferencedByPointsTransaction() {

        pointsService.createReward(
                "STF001",
                50,
                "Good performance",
                "MGR001");

        assertThrows(
                IllegalStateException.class,
                () -> userManagementService.deleteUser("MGR001"));

        assertNotNull(userService.findById("MGR001"));
    }

    @Test
    void shouldAllowDeactivatingUserWithHistoricalReferences() {

        attendanceService.recordAttendance(
                "STF001",
                monday,
                AttendanceStatus.PRESENT,
                "MGR001",
                "");

        userService.updateUserStatus("STF001", false);

        assertFalse(userService.findById("STF001").isActive());

        assertEquals(
                1,
                attendanceService.getRecordCount());

        assertThrows(
                IllegalStateException.class,
                () -> userManagementService.deleteUser("STF001"));
    }

    @Test
    void shouldRejectDeletingReviewerReferencedByEvaluation() {

        Evaluation evaluation = createEvaluation();

        evaluationService.approveEvaluation(
                evaluation.getEvaluationId(),
                userService.findById("MGR002"),
                "Reviewed and approved");

        assertEquals(
                "MGR002",
                evaluationService.findById(
                        evaluation.getEvaluationId()).getReviewedByUserId());

        assertThrows(
                IllegalStateException.class,
                () -> userManagementService.deleteUser("MGR002"));

        assertNotNull(userService.findById("MGR002"));
    }

    @Test
    void shouldRejectDeletingReviewerReferencedByPointsTransaction() {

        var reward = pointsService.createReward(
                "STF001",
                50,
                "Good performance",
                "MGR001");

        pointsService.approveTransaction(
                reward.getTransactionId(),
                "MGR002",
                "Verified and approved");

        assertEquals(
                "MGR002",
                pointsService.findTransaction(
                        reward.getTransactionId()).getReviewedByUserId());

        assertThrows(
                IllegalStateException.class,
                () -> userManagementService.deleteUser("MGR002"));

        assertNotNull(userService.findById("MGR002"));
    }
}
