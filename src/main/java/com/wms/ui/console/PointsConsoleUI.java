
package com.wms.ui.console;

import com.wms.ApplicationContext;
import com.wms.model.points.PointsTransaction;
import com.wms.model.points.PointsTransactionStatus;
import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;
import com.wms.persistence.PersistenceCoordinator;

import java.io.IOException;
import java.util.List;
import java.util.Scanner;

public final class PointsConsoleUI {

    private final ApplicationContext context;
    private final PersistenceCoordinator persistence;
    private final Scanner scanner;

    public PointsConsoleUI(
            ApplicationContext context,
            PersistenceCoordinator persistence,
            Scanner scanner) {

        this.context = context;
        this.persistence = persistence;
        this.scanner = scanner;
    }

    public void start(User currentOperator) {
        if (currentOperator == null || !currentOperator.isActive()) {
            throw new IllegalArgumentException(
                    "An active operator is required.");
        }

        if (!(currentOperator instanceof Admin)
                && !(currentOperator instanceof WarehouseManager)
                && !(currentOperator instanceof WarehouseStaff)) {
            throw new IllegalArgumentException(
                    "Unsupported operator role.");
        }

        while (true) {
            printMenu(currentOperator);

            int choice = readInt("Select an option: ");

            try {
                if (currentOperator instanceof WarehouseManager) {
                    if (handleManagerChoice(choice, currentOperator)) {
                        return;
                    }
                } else if (currentOperator instanceof Admin) {
                    if (handleAdminChoice(choice)) {
                        return;
                    }
                } else {
                    if (handleStaffChoice(choice, currentOperator)) {
                        return;
                    }
                }
            } catch (IllegalArgumentException
                    | IllegalStateException exception) {
                System.out.println(
                        "\nOperation failed: " + exception.getMessage());
            }
        }
    }

    private void printMenu(User operator) {
        System.out.println("\n========== POINTS MANAGEMENT ==========");

        if (operator instanceof WarehouseManager) {
            System.out.println("1. View All Transactions");
            System.out.println("2. View Employee Points Balance");
            System.out.println("3. View Employee Transaction History");
            System.out.println("4. Create Reward");
            System.out.println("5. Create Penalty");
            System.out.println("6. View Pending Transactions");
            System.out.println("7. Approve Transaction");
            System.out.println("8. Reject Transaction");
        } else if (operator instanceof Admin) {
            System.out.println("1. View All Transactions");
            System.out.println("2. View Employee Points Balance");
            System.out.println("3. View Employee Transaction History");
        } else {
            System.out.println("1. View My Points Balance");
            System.out.println("2. View My Transaction History");
        }

        System.out.println("0. Back");
    }

    private boolean handleManagerChoice(int choice, User manager) {
        switch (choice) {
            case 1 -> viewAllTransactions();
            case 2 -> viewEmployeeBalance();
            case 3 -> viewEmployeeHistory();
            case 4 -> createReward(manager);
            case 5 -> createPenalty(manager);
            case 6 -> viewPendingTransactions();
            case 7 -> approveTransaction(manager);
            case 8 -> rejectTransaction(manager);
            case 0 -> {
                return true;
            }
            default -> System.out.println("Invalid option.");
        }

        return false;
    }

    private boolean handleAdminChoice(int choice) {
        switch (choice) {
            case 1 -> viewAllTransactions();
            case 2 -> viewEmployeeBalance();
            case 3 -> viewEmployeeHistory();
            case 0 -> {
                return true;
            }
            default -> System.out.println("Invalid option.");
        }

        return false;
    }

    private boolean handleStaffChoice(int choice, User employee) {
        switch (choice) {
            case 1 -> viewMyBalance(employee);
            case 2 -> viewMyHistory(employee);
            case 0 -> {
                return true;
            }
            default -> System.out.println("Invalid option.");
        }

        return false;
    }

    // ---------- Balance and history ----------

    private void viewMyBalance(User employee) {
        int balance = context.getPointsService()
                .getEmployeeBalance(employee.getId());

        System.out.println("\n========== MY POINTS BALANCE ==========");
        System.out.println("Employee: " + employee.getName());
        System.out.println("Employee ID: " + employee.getId());
        System.out.println("Available points: " + balance);
    }

    private void viewEmployeeBalance() {
        WarehouseStaff employee = findWarehouseStaff(
                readText("Employee ID: "));

        if (employee == null) {
            System.out.println("Warehouse staff member not found.");
            return;
        }

        int balance = context.getPointsService()
                .getEmployeeBalance(employee.getId());

        System.out.println("\n========== EMPLOYEE POINTS BALANCE ==========");
        System.out.println("Employee: " + employee.getName());
        System.out.println("Employee ID: " + employee.getId());
        System.out.println("Account status: "
                + (employee.isActive() ? "ACTIVE" : "INACTIVE"));
        System.out.println("Available points: " + balance);
    }

    private void viewAllTransactions() {
        printTransactions(
                context.getPointsService().getAllTransactions());
    }

    private void viewPendingTransactions() {
        printTransactions(
                context.getPointsService().getPendingTransactions());
    }

    private void viewEmployeeHistory() {
        WarehouseStaff employee = findWarehouseStaff(
                readText("Employee ID: "));

        if (employee == null) {
            System.out.println("Warehouse staff member not found.");
            return;
        }

        printTransactions(
                context.getPointsService()
                        .getEmployeeTransactions(employee.getId()));
    }

    private void viewMyHistory(User employee) {
        printTransactions(
                context.getPointsService()
                        .getEmployeeTransactions(employee.getId()));
    }

    private void printTransactions(List<PointsTransaction> transactions) {
        System.out.println("\n========== POINTS TRANSACTION HISTORY ==========");

        if (transactions.isEmpty()) {
            System.out.println("No points transactions found.");
            return;
        }

        for (int i = 0; i < transactions.size(); i++) {
            PointsTransaction transaction = transactions.get(i);

            System.out.println("\n------------------------------------------");
            System.out.println("Transaction #" + (i + 1));
            System.out.println("------------------------------------------");

            printTransactionDetails(transaction);
        }

        System.out.println("\nTotal transactions: " + transactions.size());
    }

    private void printTransactionDetails(PointsTransaction transaction) {
        System.out.println("\n========== TRANSACTION DETAILS ==========");
        System.out.println("Transaction ID: "
                + transaction.getTransactionId());
        System.out.println("Employee ID: " + transaction.getEmployeeId());
        System.out.println("Type: " + transaction.getType());
        System.out.println("Points: " + transaction.getPoints());
        System.out.println("Reason: " + transaction.getReason());
        System.out.println("Created by: "
                + transaction.getCreatedByUserId());
        System.out.println("Created at: " + transaction.getCreatedAt());
        System.out.println("Status: " + transaction.getStatus());

        if (transaction.getReviewedByUserId() != null) {
            System.out.println("Reviewed by: "
                    + transaction.getReviewedByUserId());
            System.out.println("Reviewed at: "
                    + transaction.getReviewedAt());
            System.out.println("Review comment: "
                    + transaction.getReviewComment());
        }
    }

    // ---------- Create reward and penalty ----------

    private void createReward(User manager) {
        System.out.println("\n========== CREATE REWARD ==========");

        WarehouseStaff employee = readActiveEmployee();
        if (employee == null) {
            return;
        }

        int points = readPositiveInt("Reward points: ");
        String reason = readText("Reward reason: ");

        PointsTransaction reward = context.getPointsService()
                .createReward(
                        employee.getId(),
                        points,
                        reason,
                        manager.getId());

        System.out.println("\nReward proposal created successfully.");
        printTransactionDetails(reward);
        saveAfterChange();
    }

    private void createPenalty(User manager) {
        System.out.println("\n========== CREATE PENALTY ==========");

        WarehouseStaff employee = readActiveEmployee();
        if (employee == null) {
            return;
        }

        int points = readPositiveInt("Penalty points: ");
        String reason = readText("Penalty reason: ");

        PointsTransaction penalty = context.getPointsService()
                .createPenalty(
                        employee.getId(),
                        points,
                        reason,
                        manager.getId());

        System.out.println("\nPenalty proposal created successfully.");
        printTransactionDetails(penalty);
        saveAfterChange();
    }

    private WarehouseStaff readActiveEmployee() {
        String employeeId = readText("Employee ID: ");
        WarehouseStaff employee = findWarehouseStaff(employeeId);

        if (employee == null) {
            System.out.println("Warehouse staff member not found.");
            return null;
        }

        if (!employee.isActive()) {
            System.out.println(
                    "Cannot create a points transaction for inactive staff.");
            return null;
        }

        return employee;
    }

    // ---------- Approve and reject ----------

    private void approveTransaction(User manager) {
        System.out.println("\n========== APPROVE POINTS TRANSACTION ==========");

        String transactionId = readText("Transaction ID: ");

        PointsTransaction existing = context.getPointsService()
                .findTransaction(transactionId);

        if (existing == null) {
            System.out.println("Transaction not found.");
            return;
        }

        printTransactionDetails(existing);

        if (existing.getStatus() != PointsTransactionStatus.PENDING_APPROVAL) {
            System.out.println("This transaction has already been reviewed.");
            return;
        }

        String confirmation = readText(
                "Type APPROVE to confirm this decision: ");

        if (!confirmation.equals("APPROVE")) {
            System.out.println("Approval cancelled.");
            return;
        }

        String comment = readOptionalText(
                "Approval comment (optional): ");

        PointsTransaction approved = context.getPointsService()
                .approveTransaction(
                        transactionId,
                        manager.getId(),
                        comment);

        System.out.println("\nTransaction approved successfully.");
        printTransactionDetails(approved);

        System.out.println("Updated employee balance: "
                + context.getPointsService()
                        .getEmployeeBalance(approved.getEmployeeId()));

        saveAfterChange();
    }

    private void rejectTransaction(User manager) {
        System.out.println("\n========== REJECT POINTS TRANSACTION ==========");

        String transactionId = readText("Transaction ID: ");

        PointsTransaction existing = context.getPointsService()
                .findTransaction(transactionId);

        if (existing == null) {
            System.out.println("Transaction not found.");
            return;
        }

        printTransactionDetails(existing);

        if (existing.getStatus() != PointsTransactionStatus.PENDING_APPROVAL) {
            System.out.println("This transaction has already been reviewed.");
            return;
        }

        String confirmation = readText(
                "Type REJECT to confirm this decision: ");

        if (!confirmation.equals("REJECT")) {
            System.out.println("Rejection cancelled.");
            return;
        }

        String reason = readText("Rejection reason: ");

        PointsTransaction rejected = context.getPointsService()
                .rejectTransaction(
                        transactionId,
                        manager.getId(),
                        reason);

        System.out.println("\nTransaction rejected successfully.");
        printTransactionDetails(rejected);
        saveAfterChange();
    }

    // ---------- Helpers ----------

    private WarehouseStaff findWarehouseStaff(String employeeId) {
        if (employeeId == null || employeeId.isBlank()) {
            return null;
        }

        return context.getUserService()
                .getAllUsers()
                .stream()
                .filter(user -> user.getId()
                        .equalsIgnoreCase(employeeId.trim()))
                .filter(WarehouseStaff.class::isInstance)
                .map(WarehouseStaff.class::cast)
                .findFirst()
                .orElse(null);
    }

    private int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            String value = scanner.nextLine().trim();

            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException exception) {
                System.out.println("Enter a valid whole number.");
            }
        }
    }

    private int readPositiveInt(String prompt) {
        while (true) {
            int value = readInt(prompt);

            if (value > 0) {
                return value;
            }

            System.out.println("Points must be greater than zero.");
        }
    }

    private String readText(String prompt) {
        while (true) {
            System.out.print(prompt);
            String value = scanner.nextLine().trim();

            if (!value.isEmpty()) {
                return value;
            }

            System.out.println("This field cannot be empty.");
        }
    }

    private String readOptionalText(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }

    private void saveAfterChange() {
        try {
            var snapshot = persistence.save();

            System.out.println("Points data saved successfully.");
            System.out.println("Snapshot: " + snapshot);

        } catch (IOException exception) {
            System.out.println(
                    "\nWARNING: Points transaction changed in memory "
                            + "but could not be saved.");
            System.out.println("Reason: " + exception.getMessage());
            System.out.println("Use Save Data to retry.");
        }
    }
}
