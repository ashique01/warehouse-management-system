
package com.wms.service;

import com.wms.concurrent.ApplicationLock;
import com.wms.model.points.Penalty;
import com.wms.model.points.PointsTransaction;
import com.wms.model.points.PointsTransactionStatus;
import com.wms.model.points.Reward;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.UUID;

public class PointsService {

    private final UserService userService;
    private final ApplicationLock applicationLock;

    private final Map<String, PointsTransaction> transactions = new HashMap<>();

    private final Map<String, Integer> employeeBalances = new HashMap<>();

    /**
     * Compatibility constructor for standalone usage and existing tests.
     *
     * Production application code should inject the shared ApplicationLock.
     */
    public PointsService(UserService userService) {
        this(
                userService,
                Objects.requireNonNull(
                        userService,
                        "User service cannot be null.")
                        .getApplicationLock());
    }

    public PointsService(
            UserService userService,
            ApplicationLock applicationLock) {
        this.userService = Objects.requireNonNull(
                userService,
                "User service cannot be null");

        this.applicationLock = Objects.requireNonNull(
                applicationLock,
                "Application lock cannot be null");

        if (this.userService.getApplicationLock() != this.applicationLock) {
            throw new IllegalArgumentException(
                    "Points service and user service must share the same application lock.");
        }
    }

    // Package-private: used to verify shared lock wiring.
    ApplicationLock getApplicationLock() {
        return applicationLock;
    }

    // ---------- Restore persisted transactions ----------

    public void restoreTransactions(
            Collection<PointsTransaction> restoredTransactions) {
        applicationLock.write(() -> {
            if (restoredTransactions == null) {
                throw new IllegalArgumentException(
                        "Restored transactions cannot be null");
            }

            if (!transactions.isEmpty() || !employeeBalances.isEmpty()) {
                throw new IllegalStateException(
                        "Transactions can only be restored into an empty service");
            }

            Map<String, PointsTransaction> restoredMap = new HashMap<>();

            // Validate and index all transactions first.
            for (PointsTransaction transaction : restoredTransactions) {
                if (transaction == null) {
                    throw new IllegalArgumentException(
                            "Restored transaction cannot be null");
                }

                String transactionId = transaction.getTransactionId();

                if (restoredMap.putIfAbsent(
                        transactionId, transaction) != null) {
                    throw new IllegalArgumentException(
                            "Duplicate transaction ID: " + transactionId);
                }

                // Historical records remain valid after employee deactivation.
                validateEmployeeExists(transaction.getEmployeeId());

                if (!(transaction instanceof Reward)
                        && !(transaction instanceof Penalty)) {
                    throw new IllegalArgumentException(
                            "Unsupported points transaction type: "
                                    + transaction.getType());
                }
            }

            // Reconstruct balances from approved transactions only.
            Map<String, Integer> restoredBalances = new HashMap<>();

            List<PointsTransaction> approvedTransactions = restoredMap.values().stream()
                    .filter(transaction -> transaction.getStatus() == PointsTransactionStatus.APPROVED)
                    .sorted(
                            Comparator
                                    .comparing(
                                            PointsTransaction::getReviewedAt)
                                    .thenComparing(
                                            PointsTransaction::getTransactionId))
                    .toList();

            for (PointsTransaction transaction : approvedTransactions) {
                String employeeId = transaction.getEmployeeId();

                int currentBalance = restoredBalances.getOrDefault(
                        employeeId, 0);

                int newBalance;

                if (transaction instanceof Reward) {
                    newBalance = Math.addExact(
                            currentBalance,
                            transaction.getPoints());
                } else {
                    newBalance = currentBalance - transaction.getPoints();

                    if (newBalance < 0) {
                        throw new IllegalArgumentException(
                                "Approved penalty creates a negative balance "
                                        + "for employee: " + employeeId);
                    }
                }

                restoredBalances.put(employeeId, newBalance);
            }

            // Commit only after every validation and calculation succeeds.
            transactions.putAll(restoredMap);
            employeeBalances.putAll(restoredBalances);
        });
    }

    // ---------- Create reward proposal ----------

    public Reward createReward(
            String employeeId,
            int points,
            String reason,
            String managerId) {
        return applicationLock.write(() -> {
            WarehouseStaff employee = validateEmployee(employeeId);
            WarehouseManager manager = validateManager(managerId);

            validatePoints(points);
            validateReason(reason);

            Reward reward = new Reward(
                    UUID.randomUUID().toString(),
                    employee.getId(),
                    points,
                    reason,
                    manager.getId(),
                    Instant.now(),
                    PointsTransactionStatus.PENDING_APPROVAL,
                    null,
                    null,
                    "");

            transactions.put(reward.getTransactionId(), reward);

            return reward;
        });
    }

    // ---------- Create penalty proposal ----------

    public Penalty createPenalty(
            String employeeId,
            int points,
            String reason,
            String managerId) {
        return applicationLock.write(() -> {
            WarehouseStaff employee = validateEmployee(employeeId);
            WarehouseManager manager = validateManager(managerId);

            validatePoints(points);
            validateReason(reason);

            Penalty penalty = new Penalty(
                    UUID.randomUUID().toString(),
                    employee.getId(),
                    points,
                    reason,
                    manager.getId(),
                    Instant.now(),
                    PointsTransactionStatus.PENDING_APPROVAL,
                    null,
                    null,
                    "");

            transactions.put(penalty.getTransactionId(), penalty);

            return penalty;
        });
    }

    // ---------- Approve transaction ----------

    public PointsTransaction approveTransaction(
            String transactionId,
            String managerId,
            String comment) {
        return applicationLock.write(() -> {
            WarehouseManager manager = validateManager(managerId);

            PointsTransaction transaction = findRequiredTransaction(transactionId);

            ensurePending(transaction);

            int currentBalance = getBalanceInternal(
                    transaction.getEmployeeId());

            int newBalance;

            if (transaction instanceof Reward) {
                newBalance = Math.addExact(
                        currentBalance,
                        transaction.getPoints());
            } else if (transaction instanceof Penalty) {
                newBalance = currentBalance - transaction.getPoints();

                if (newBalance < 0) {
                    throw new IllegalStateException(
                            "Penalty exceeds employee's available points");
                }
            } else {
                throw new IllegalStateException(
                        "Unsupported points transaction type");
            }

            PointsTransaction approved = transaction.withReview(
                    PointsTransactionStatus.APPROVED,
                    manager.getId(),
                    comment,
                    Instant.now());

            // Both changes happen only after validation succeeds.
            transactions.put(approved.getTransactionId(), approved);

            employeeBalances.put(
                    transaction.getEmployeeId(),
                    newBalance);

            return approved;
        });
    }

    // ---------- Reject transaction ----------

    public PointsTransaction rejectTransaction(
            String transactionId,
            String managerId,
            String reason) {
        return applicationLock.write(() -> {
            WarehouseManager manager = validateManager(managerId);

            if (reason == null || reason.isBlank()) {
                throw new IllegalArgumentException(
                        "A rejection reason is required");
            }

            PointsTransaction transaction = findRequiredTransaction(transactionId);

            ensurePending(transaction);

            PointsTransaction rejected = transaction.withReview(
                    PointsTransactionStatus.REJECTED,
                    manager.getId(),
                    reason,
                    Instant.now());

            transactions.put(rejected.getTransactionId(), rejected);

            return rejected;
        });
    }

    // ---------- Read employee balance ----------

    public int getEmployeeBalance(String employeeId) {
        return applicationLock.read(() -> {
            validateEmployeeExists(employeeId);

            return getBalanceInternal(employeeId.trim());
        });
    }

    // ---------- Find transaction ----------

    public PointsTransaction findTransaction(String transactionId) {
        return applicationLock.read(() -> {
            if (transactionId == null || transactionId.isBlank()) {
                throw new IllegalArgumentException(
                        "Transaction ID cannot be empty");
            }

            return transactions.get(transactionId.trim());
        });
    }

    // ---------- Transaction history ----------

    public List<PointsTransaction> getAllTransactions() {
        return applicationLock.read(() -> transactions.values().stream()
                .sorted(Comparator.comparing(
                        PointsTransaction::getCreatedAt))
                .toList());
    }

    public List<PointsTransaction> getEmployeeTransactions(
            String employeeId) {
        return applicationLock.read(() -> {
            validateEmployeeExists(employeeId);

            String id = employeeId.trim();

            return transactions.values().stream()
                    .filter(transaction -> transaction.getEmployeeId().equals(id))
                    .sorted(Comparator.comparing(
                            PointsTransaction::getCreatedAt))
                    .toList();
        });
    }

    public List<PointsTransaction> getPendingTransactions() {
        return applicationLock.read(() -> transactions.values().stream()
                .filter(transaction -> transaction.getStatus() == PointsTransactionStatus.PENDING_APPROVAL)
                .sorted(Comparator.comparing(
                        PointsTransaction::getCreatedAt))
                .toList());
    }

    public int getTransactionCount() {
        return applicationLock.read(transactions::size);
    }

    // ---------- Private validation helpers ----------

    private WarehouseStaff validateEmployee(String employeeId) {
        User user = validateEmployeeExists(employeeId);

        if (!(user instanceof WarehouseStaff)
                || !user.isActive()) {
            throw new IllegalArgumentException(
                    "An active warehouse staff member is required");
        }

        return (WarehouseStaff) user;
    }

    private User validateEmployeeExists(String employeeId) {
        if (employeeId == null || employeeId.isBlank()) {
            throw new IllegalArgumentException(
                    "Employee ID cannot be empty");
        }

        User user = userService.findById(employeeId.trim());

        if (!(user instanceof WarehouseStaff)) {
            throw new IllegalArgumentException(
                    "Points transactions are only available for warehouse staff");
        }

        return user;
    }

    private WarehouseManager validateManager(String managerId) {
        if (managerId == null || managerId.isBlank()) {
            throw new IllegalArgumentException(
                    "Manager ID cannot be empty");
        }

        User user = userService.findById(managerId.trim());

        if (!(user instanceof WarehouseManager)
                || !user.isActive()) {
            throw new IllegalArgumentException(
                    "An active warehouse manager is required");
        }

        return (WarehouseManager) user;
    }

    private PointsTransaction findRequiredTransaction(
            String transactionId) {
        if (transactionId == null || transactionId.isBlank()) {
            throw new IllegalArgumentException(
                    "Transaction ID cannot be empty");
        }

        PointsTransaction transaction = transactions.get(transactionId.trim());

        if (transaction == null) {
            throw new NoSuchElementException(
                    "Points transaction not found");
        }

        return transaction;
    }

    private void ensurePending(PointsTransaction transaction) {
        if (transaction.getStatus() != PointsTransactionStatus.PENDING_APPROVAL) {
            throw new IllegalStateException(
                    "Only pending transactions can be reviewed");
        }
    }

    private int getBalanceInternal(String employeeId) {
        return employeeBalances.getOrDefault(employeeId, 0);
    }

    private void validatePoints(int points) {
        if (points <= 0) {
            throw new IllegalArgumentException(
                    "Points must be greater than zero");
        }
    }

    private void validateReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException(
                    "A transaction reason is required");
        }
    }

    boolean referencesUser(String userId) {
        return applicationLock.read(() -> transactions.values().stream()
                .anyMatch(transaction -> transaction.getEmployeeId().equals(userId)
                        || transaction.getCreatedByUserId().equals(userId)
                        || userId.equals(transaction.getReviewedByUserId())));
    }
}
