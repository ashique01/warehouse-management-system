package com.wms.service;

import com.wms.model.points.Penalty;
import com.wms.model.points.PointsTransaction;
import com.wms.model.points.PointsTransactionStatus;
import com.wms.model.points.Reward;
import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;
import com.wms.concurrent.ApplicationLock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.time.Instant;
import java.util.ArrayList;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

class PointsServiceTest {

    private UserService userService;
    private PointsService pointsService;

    private final User employee = new WarehouseStaff(
            "STF001",
            "Test Employee",
            "employee@wms.local");

    private final User manager = new WarehouseManager(
            "MGR001",
            "Test Manager",
            "manager@wms.local");

    private final User secondManager = new WarehouseManager(
            "MGR002",
            "Second Manager",
            "manager2@wms.local");

    private final User admin = new Admin(
            "ADM001",
            "Test Admin",
            "admin@wms.local");

    @BeforeEach
    void setUp() {
        userService = new UserService();

        userService.addUser(employee);
        userService.addUser(manager);
        userService.addUser(secondManager);
        userService.addUser(admin);

        pointsService = new PointsService(userService);
    }

    private Reward createReward() {
        return pointsService.createReward(
                "STF001",
                50,
                "Excellent warehouse performance",
                "MGR001");
    }

    private Penalty createPenalty(int points) {
        return pointsService.createPenalty(
                "STF001",
                points,
                "Failure to follow warehouse procedures",
                "MGR001");
    }

    @Test
    void shouldRejectDifferentApplicationLock() {
        ApplicationLock differentLock = new ApplicationLock();

        assertThrows(
                IllegalArgumentException.class,
                () -> new PointsService(userService, differentLock));
    }

    @Test
    void shouldCreatePendingReward() {
        Reward reward = createReward();

        assertNotNull(reward.getTransactionId());
        assertEquals(50, reward.getPoints());
        assertEquals("REWARD", reward.getType());

        assertEquals(
                PointsTransactionStatus.PENDING_APPROVAL,
                reward.getStatus());

        assertEquals(0, pointsService.getEmployeeBalance("STF001"));
    }

    @Test
    void shouldCreatePendingPenalty() {
        Penalty penalty = createPenalty(10);

        assertEquals("PENALTY", penalty.getType());
        assertEquals(10, penalty.getPoints());

        assertEquals(
                PointsTransactionStatus.PENDING_APPROVAL,
                penalty.getStatus());

        assertEquals(0, pointsService.getEmployeeBalance("STF001"));
    }

    @Test
    void shouldApproveRewardAndIncreaseBalance() {
        Reward reward = createReward();

        PointsTransaction approved = pointsService.approveTransaction(
                reward.getTransactionId(),
                "MGR002",
                "Verified performance");

        assertEquals(
                PointsTransactionStatus.APPROVED,
                approved.getStatus());

        assertEquals("MGR002", approved.getReviewedByUserId());
        assertNotNull(approved.getReviewedAt());

        assertEquals(50, pointsService.getEmployeeBalance("STF001"));
    }

    @Test
    void shouldNotApplyRewardBeforeApproval() {
        createReward();

        assertEquals(0, pointsService.getEmployeeBalance("STF001"));
    }

    @Test
    void shouldRejectRewardWithoutChangingBalance() {
        Reward reward = createReward();

        PointsTransaction rejected = pointsService.rejectTransaction(
                reward.getTransactionId(),
                "MGR002",
                "Insufficient supporting evidence");

        assertEquals(
                PointsTransactionStatus.REJECTED,
                rejected.getStatus());

        assertEquals(0, pointsService.getEmployeeBalance("STF001"));
    }

    @Test
    void shouldRejectPenaltyWithoutChangingBalance() {
        Penalty penalty = createPenalty(10);

        pointsService.rejectTransaction(
                penalty.getTransactionId(),
                "MGR002",
                "Penalty not justified");

        assertEquals(0, pointsService.getEmployeeBalance("STF001"));
    }

    @Test
    void shouldDeductApprovedPenalty() {
        Reward reward = createReward();

        pointsService.approveTransaction(
                reward.getTransactionId(),
                "MGR002",
                "Approved");

        Penalty penalty = createPenalty(20);

        pointsService.approveTransaction(
                penalty.getTransactionId(),
                "MGR002",
                "Penalty approved");

        assertEquals(30, pointsService.getEmployeeBalance("STF001"));
    }

    @Test
    void shouldRejectPenaltyThatExceedsAvailableBalance() {
        Penalty penalty = createPenalty(10);

        assertThrows(
                IllegalStateException.class,
                () -> pointsService.approveTransaction(
                        penalty.getTransactionId(),
                        "MGR002",
                        "Approve penalty"));

        assertEquals(0, pointsService.getEmployeeBalance("STF001"));

        assertEquals(
                PointsTransactionStatus.PENDING_APPROVAL,
                pointsService.findTransaction(
                        penalty.getTransactionId()).getStatus());
    }

    @Test
    void shouldPreventDuplicateApproval() {
        Reward reward = createReward();

        pointsService.approveTransaction(
                reward.getTransactionId(),
                "MGR002",
                "Approved");

        assertThrows(
                IllegalStateException.class,
                () -> pointsService.approveTransaction(
                        reward.getTransactionId(),
                        "MGR002",
                        "Approve again"));

        assertEquals(50, pointsService.getEmployeeBalance("STF001"));
    }

    @Test
    void shouldPreventRejectingApprovedTransaction() {
        Reward reward = createReward();

        pointsService.approveTransaction(
                reward.getTransactionId(),
                "MGR002",
                "Approved");

        assertThrows(
                IllegalStateException.class,
                () -> pointsService.rejectTransaction(
                        reward.getTransactionId(),
                        "MGR002",
                        "Reject after approval"));
    }

    @Test
    void shouldRejectAdminCreatingReward() {
        assertThrows(
                IllegalArgumentException.class,
                () -> pointsService.createReward(
                        "STF001",
                        20,
                        "Reward reason",
                        "ADM001"));
    }

    @Test
    void shouldRejectInactiveManager() {
        userService.updateUserStatus("MGR001", false);

        assertThrows(
                IllegalArgumentException.class,
                this::createReward);
    }

    @Test
    void shouldRejectTransactionForAdminEmployee() {
        assertThrows(
                IllegalArgumentException.class,
                () -> pointsService.createReward(
                        "ADM001",
                        20,
                        "Reward reason",
                        "MGR001"));
    }

    @Test
    void shouldRejectZeroOrNegativePoints() {
        assertThrows(
                IllegalArgumentException.class,
                () -> pointsService.createReward(
                        "STF001", 0, "Reason", "MGR001"));

        assertThrows(
                IllegalArgumentException.class,
                () -> pointsService.createPenalty(
                        "STF001", -5, "Reason", "MGR001"));
    }

    @Test
    void shouldRejectBlankTransactionReason() {
        assertThrows(
                IllegalArgumentException.class,
                () -> pointsService.createReward(
                        "STF001", 20, " ", "MGR001"));
    }

    @Test
    void shouldReturnEmployeeTransactionHistory() {
        Reward reward = createReward();
        Penalty penalty = createPenalty(10);

        List<PointsTransaction> history = pointsService.getEmployeeTransactions("STF001");

        assertEquals(2, history.size());
        assertTrue(history.stream().anyMatch(
                t -> t.getTransactionId().equals(
                        reward.getTransactionId())));
        assertTrue(history.stream().anyMatch(
                t -> t.getTransactionId().equals(
                        penalty.getTransactionId())));
    }

    @Test
    void shouldReturnOnlyPendingTransactions() {
        Reward reward = createReward();
        createPenalty(10);

        pointsService.approveTransaction(
                reward.getTransactionId(),
                "MGR002",
                "Approved");

        assertEquals(1, pointsService.getPendingTransactions().size());
    }

    @Test
    void shouldReturnImmutableTransactionHistory() {
        createReward();

        List<PointsTransaction> history = pointsService.getAllTransactions();

        assertThrows(
                UnsupportedOperationException.class,
                history::clear);
    }

    @Test
    void shouldReturnZeroForNewEmployeeBalance() {
        assertEquals(0, pointsService.getEmployeeBalance("STF001"));
    }

    @Test
    void shouldRejectMissingRejectionReason() {
        Reward reward = createReward();

        assertThrows(
                IllegalArgumentException.class,
                () -> pointsService.rejectTransaction(
                        reward.getTransactionId(),
                        "MGR002",
                        " "));

        assertEquals(
                PointsTransactionStatus.PENDING_APPROVAL,
                pointsService.findTransaction(
                        reward.getTransactionId()).getStatus());
    }

    @Test
    void shouldRestoreApprovedRewardsAndPenaltiesInApprovalOrder() {
        Instant firstApproval = Instant.parse("2026-12-01T10:00:00Z");
        Instant secondApproval = Instant.parse("2026-12-02T10:00:00Z");

        Reward reward = new Reward(
                "REW001",
                "STF001",
                100,
                "Performance reward",
                "MGR001",
                Instant.parse("2026-12-01T09:00:00Z"),
                PointsTransactionStatus.APPROVED,
                "MGR002",
                firstApproval,
                "Approved");

        Penalty penalty = new Penalty(
                "PEN001",
                "STF001",
                30,
                "Procedure violation",
                "MGR001",
                Instant.parse("2026-12-01T08:00:00Z"),
                PointsTransactionStatus.APPROVED,
                "MGR002",
                secondApproval,
                "Approved");

        pointsService.restoreTransactions(List.of(penalty, reward));

        assertEquals(2, pointsService.getTransactionCount());
        assertEquals(70, pointsService.getEmployeeBalance("STF001"));
    }

    @Test
    void shouldIgnorePendingAndRejectedTransactionsWhenRestoringBalance() {
        Reward approved = new Reward(
                "REW001", "STF001", 100,
                "Approved reward", "MGR001",
                Instant.parse("2026-12-01T09:00:00Z"),
                PointsTransactionStatus.APPROVED,
                "MGR002",
                Instant.parse("2026-12-01T10:00:00Z"),
                "Approved");

        Reward pending = new Reward(
                "REW002", "STF001", 50,
                "Pending reward", "MGR001",
                Instant.parse("2026-12-02T09:00:00Z"),
                PointsTransactionStatus.PENDING_APPROVAL,
                null, null, "");

        Penalty rejected = new Penalty(
                "PEN001", "STF001", 40,
                "Rejected penalty", "MGR001",
                Instant.parse("2026-12-03T09:00:00Z"),
                PointsTransactionStatus.REJECTED,
                "MGR002",
                Instant.parse("2026-12-03T10:00:00Z"),
                "Rejected");

        pointsService.restoreTransactions(
                List.of(approved, pending, rejected));

        assertEquals(3, pointsService.getTransactionCount());
        assertEquals(100, pointsService.getEmployeeBalance("STF001"));
        assertEquals(1, pointsService.getPendingTransactions().size());
    }

    @Test
    void shouldRejectDuplicateTransactionIdsDuringRestoration() {
        Reward first = new Reward(
                "DUP001", "STF001", 50,
                "First reward", "MGR001",
                Instant.now(),
                PointsTransactionStatus.PENDING_APPROVAL,
                null, null, "");

        Reward second = new Reward(
                "DUP001", "STF001", 100,
                "Second reward", "MGR001",
                Instant.now(),
                PointsTransactionStatus.PENDING_APPROVAL,
                null, null, "");

        assertThrows(
                IllegalArgumentException.class,
                () -> pointsService.restoreTransactions(
                        List.of(first, second)));

        assertEquals(0, pointsService.getTransactionCount());
        assertEquals(0, pointsService.getEmployeeBalance("STF001"));
    }

    @Test
    void shouldRejectUnknownEmployeeDuringRestoration() {
        Reward reward = new Reward(
                "REW001", "UNKNOWN", 50,
                "Historical reward", "MGR001",
                Instant.now(),
                PointsTransactionStatus.PENDING_APPROVAL,
                null, null, "");

        assertThrows(
                NoSuchElementException.class,
                () -> pointsService.restoreTransactions(List.of(reward)));

        assertEquals(0, pointsService.getTransactionCount());
    }

    @Test
    void shouldRejectNullRestorationCollection() {
        assertThrows(
                IllegalArgumentException.class,
                () -> pointsService.restoreTransactions(null));
    }

    @Test
    void shouldRejectNullTransactionDuringRestoration() {
        List<PointsTransaction> records = new ArrayList<>();
        records.add(null);

        assertThrows(
                IllegalArgumentException.class,
                () -> pointsService.restoreTransactions(records));

        assertEquals(0, pointsService.getTransactionCount());
    }

    @Test
    void shouldRejectRestorationIntoNonEmptyService() {
        createReward();

        Reward restored = new Reward(
                "REW002", "STF001", 50,
                "Another reward", "MGR001",
                Instant.now(),
                PointsTransactionStatus.PENDING_APPROVAL,
                null, null, "");

        assertThrows(
                IllegalStateException.class,
                () -> pointsService.restoreTransactions(List.of(restored)));

        assertEquals(1, pointsService.getTransactionCount());
    }

    @Test
    void shouldRejectApprovedPenaltyThatCreatesNegativeBalance() {
        Penalty penalty = new Penalty(
                "PEN001", "STF001", 50,
                "Invalid historical penalty", "MGR001",
                Instant.parse("2026-12-01T09:00:00Z"),
                PointsTransactionStatus.APPROVED,
                "MGR002",
                Instant.parse("2026-12-01T10:00:00Z"),
                "Approved");

        assertThrows(
                IllegalArgumentException.class,
                () -> pointsService.restoreTransactions(List.of(penalty)));

        assertEquals(0, pointsService.getTransactionCount());
        assertEquals(0, pointsService.getEmployeeBalance("STF001"));
    }

    @Test
    void shouldRejectRewardBalanceOverflowDuringRestoration() {
        Reward first = new Reward(
                "REW001", "STF001", Integer.MAX_VALUE,
                "Large reward", "MGR001",
                Instant.parse("2026-12-01T08:00:00Z"),
                PointsTransactionStatus.APPROVED,
                "MGR002",
                Instant.parse("2026-12-01T09:00:00Z"),
                "Approved");

        Reward second = new Reward(
                "REW002", "STF001", 1,
                "Overflow reward", "MGR001",
                Instant.parse("2026-12-02T08:00:00Z"),
                PointsTransactionStatus.APPROVED,
                "MGR002",
                Instant.parse("2026-12-02T09:00:00Z"),
                "Approved");

        assertThrows(
                ArithmeticException.class,
                () -> pointsService.restoreTransactions(
                        List.of(first, second)));

        assertEquals(0, pointsService.getTransactionCount());
    }

}