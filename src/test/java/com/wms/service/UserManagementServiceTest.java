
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
