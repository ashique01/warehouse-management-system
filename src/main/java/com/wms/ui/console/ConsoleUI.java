
package com.wms.ui.console;

import com.wms.ApplicationContext;
import com.wms.model.inventory.Product;
import com.wms.model.transaction.StockTransaction;
import com.wms.model.user.User;
import com.wms.persistence.PersistenceCoordinator;
import com.wms.model.user.Admin;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;
import com.wms.model.attendance.AttendanceRecord;
import com.wms.model.attendance.AttendanceStatus;
import com.wms.model.evaluation.Evaluation;
import com.wms.model.evaluation.EvaluationStatus;

import java.io.IOException;
import java.util.List;
import java.util.Scanner;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.NoSuchElementException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.DayOfWeek;

public final class ConsoleUI {

    private final ApplicationContext context;
    private final PersistenceCoordinator persistence;
    private final Scanner scanner;
    private final PointsConsoleUI pointsConsoleUI;
    private final ReportConsoleUI reportConsoleUI;

    private User currentOperator;
    private boolean running;

    public ConsoleUI(
            ApplicationContext context,
            PersistenceCoordinator persistence) {

        this.context = context;
        this.persistence = persistence;
        this.scanner = new Scanner(System.in);
        this.pointsConsoleUI = new PointsConsoleUI(
                context,
                persistence,
                scanner);
        this.reportConsoleUI = new ReportConsoleUI(context, scanner);
    }

    public void start() {

        printHeader();

        if (!selectOperator()) {
            System.out.println("No active operator selected. Exiting.");
            return;
        }

        running = true;

        while (running) {
            printMainMenu();

            int choice = readInt("Select an option: ");

            try {
                switch (choice) {
                    case 1 -> showDashboard();
                    case 2 -> inventoryMenu();
                    case 3 -> userManagementMenu();
                    case 4 -> showTransactionHistory();
                    case 5 -> saveData();
                    case 6 -> switchOperator();
                    case 7 -> attendanceMenu();
                    case 8 -> evaluationMenu();
                    case 9 -> pointsConsoleUI.start(currentOperator);
                    case 10 -> reportConsoleUI.start(currentOperator);
                    case 0 -> exitApplication();
                    default -> System.out.println(
                            "Invalid option. Please try again.");
                }
            } catch (IllegalArgumentException
                    | IllegalStateException exception) {

                System.out.println(
                        "\nOperation failed: " + exception.getMessage());
            }
        }
    }

    private void printHeader() {
        System.out.println();
        System.out.println("==========================================");
        System.out.println("       WAREHOUSE MANAGEMENT SYSTEM");
        System.out.println("==========================================");
        System.out.println("Data directory: "
                + context.getDataDirectory());
    }

    private boolean selectOperator() {

        List<User> activeUsers = context.getUserService()
                .getAllUsers()
                .stream()
                .filter(User::isActive)
                .toList();

        if (activeUsers.isEmpty()) {

            if (context.getUserService().getUserCount() == 0) {
                return createInitialAdministrator();
            }

            System.out.println(
                    "\nNo active users are available. "
                            + "An existing administrator must reactivate a user.");

            return false;
        }

        System.out.println("\n========== OPERATOR SELECTION ==========");

        for (int i = 0; i < activeUsers.size(); i++) {
            User user = activeUsers.get(i);

            System.out.printf(
                    "%d. %s | %s | %s%n",
                    i + 1,
                    user.getName(),
                    user.getRole(),
                    user.getId());
        }

        System.out.println("0. Exit");

        while (true) {
            int choice = readInt("\nSelect operator: ");

            if (choice == 0) {
                return false;
            }

            if (choice >= 1 && choice <= activeUsers.size()) {
                currentOperator = activeUsers.get(choice - 1);

                System.out.println(
                        "\nWelcome, " + currentOperator.getName()
                                + " (" + currentOperator.getRole() + ")");

                return true;
            }

            System.out.println("Invalid operator selection.");
        }
    }

    private boolean createInitialAdministrator() {

        System.out.println("\n==========================================");
        System.out.println("       INITIAL ADMINISTRATOR SETUP");
        System.out.println("==========================================");
        System.out.println("No users exist. Create the first administrator.");
        System.out.println("This setup is only available on a fresh installation.");

        try {
            System.out.print("\nAdministrator ID: ");
            String id = scanner.nextLine().trim();

            System.out.print("Administrator name: ");
            String name = scanner.nextLine().trim();

            System.out.print("Administrator email: ");
            String email = scanner.nextLine().trim();

            Admin administrator = new Admin(id, name, email);

            context.getUserService().addUser(administrator);

            currentOperator = administrator;

            System.out.println("\nAdministrator created successfully.");

            try {
                var snapshot = persistence.save();

                System.out.println("Initial data saved successfully.");
                System.out.println("Snapshot: " + snapshot);

            } catch (IOException exception) {
                System.out.println(
                        "\nWARNING: Initial administrator could not be saved.");
                System.out.println("Reason: " + exception.getMessage());
                System.out.println(
                        "The administrator exists in memory for this session.");
                System.out.println(
                        "Try saving again before exiting.");
            }

            return true;

        } catch (IllegalArgumentException exception) {

            System.out.println(
                    "\nAdministrator setup failed: " + exception.getMessage());

            return false;
        }
    }

    private void printMainMenu() {

        System.out.println("\n==========================================");
        System.out.println(" WMS MAIN MENU");
        System.out.println("==========================================");

        System.out.println(
                "Operator: " + currentOperator.getName()
                        + " [" + currentOperator.getRole() + "]");

        System.out.println("------------------------------------------");
        System.out.println("1. Dashboard");
        System.out.println("2. Inventory Management");
        System.out.println("3. User Management");
        System.out.println("4. Stock Transaction History");
        System.out.println("5. Save Data");
        System.out.println("6. Switch Operator");
        System.out.println("7. Attendance Management");
        System.out.println("8. Evaluation Management");
        System.out.println("9. Points & Rewards Management");
        System.out.println("10. Report Management");
        System.out.println("0. Exit");
        System.out.println("------------------------------------------");
    }

    private void showDashboard() {

        System.out.println("\n========== WMS DASHBOARD ==========");

        System.out.println(
                "Total users: "
                        + context.getUserService().getUserCount());

        System.out.println(
                "Total products: "
                        + context.getInventoryService().getProductCount());

        System.out.println(
                "Stock transactions: "
                        + context.getInventoryService().getTransactionCount());

        System.out.println(
                "Attendance records: "
                        + context.getAttendanceService().getRecordCount());

        System.out.println(
                "Evaluations: "
                        + context.getEvaluationService().getEvaluationCount());

        System.out.println(
                "Points transactions: "
                        + context.getPointsService().getTransactionCount());

        long lowStockCount = context.getInventoryService()
                .getAllProducts()
                .stream()
                .filter(Product::isActive)
                .filter(Product::isLowStock)
                .count();

        System.out.println("Low-stock products: " + lowStockCount);
        System.out.println("===================================");
    }

    private boolean canManageInventory() {
        return currentOperator instanceof Admin
                || currentOperator instanceof WarehouseManager;
    }

    private boolean canManageAttendance() {
        return currentOperator instanceof Admin
                || currentOperator instanceof WarehouseManager;
    }

    private void requireAttendanceManager() {
        if (!canManageAttendance()) {
            throw new IllegalStateException(
                    "Only administrators and warehouse managers "
                            + "can manage attendance.");
        }
    }

    private void attendanceMenu() {
        boolean manager = canManageAttendance();

        while (true) {
            System.out.println("\n========== ATTENDANCE MANAGEMENT ==========");

            if (manager) {
                System.out.println("1. View All Attendance Records");
                System.out.println("2. View Employee Attendance");
                System.out.println("3. Record Attendance");
                System.out.println("4. Update Attendance");
                System.out.println("5. Calculate Attendance Score");
            } else {
                System.out.println("1. View My Attendance");
                System.out.println("2. Calculate My Attendance Score");
            }

            System.out.println("0. Back");

            int choice = readInt("Select an option: ");

            try {
                if (manager) {
                    switch (choice) {
                        case 1 -> viewAllAttendance();
                        case 2 -> viewEmployeeAttendance();
                        case 3 -> recordAttendance();
                        case 4 -> updateAttendance();
                        case 5 -> calculateAttendanceScore();
                        case 0 -> {
                            return;
                        }
                        default -> System.out.println("Invalid option.");
                    }
                } else {
                    switch (choice) {
                        case 1 -> viewMyAttendance();
                        case 2 -> calculateMyAttendanceScore();
                        case 0 -> {
                            return;
                        }
                        default -> System.out.println("Invalid option.");
                    }
                }
            } catch (IllegalArgumentException | IllegalStateException exception) {
                System.out.println("\nOperation failed: " + exception.getMessage());
            }
        }
    }

    private boolean canManageEvaluations() {
        return currentOperator instanceof Admin
                || currentOperator instanceof WarehouseManager;
    }

    private boolean canReviewEvaluations() {
        return currentOperator instanceof WarehouseManager
                && currentOperator.isActive();
    }

    private void requireEvaluationManager() {
        if (!canReviewEvaluations()) {
            throw new IllegalStateException(
                    "Only active warehouse managers can create or review evaluations.");
        }
    }

    private void evaluationMenu() {
        boolean managerAccess = canManageEvaluations();

        while (true) {
            System.out.println("\n========== EVALUATION MANAGEMENT ==========");

            if (managerAccess) {
                System.out.println("1. View All Evaluations");
                System.out.println("2. View Employee Evaluations");

                if (canReviewEvaluations()) {
                    System.out.println("3. Create Weekly Evaluation");
                    System.out.println("4. Approve Evaluation");
                    System.out.println("5. Reject Evaluation");
                }
            } else {
                System.out.println("1. View My Evaluations");
            }

            System.out.println("0. Back");

            int choice = readInt("Select an option: ");

            try {
                if (managerAccess) {
                    switch (choice) {
                        case 1 -> viewAllEvaluations();
                        case 2 -> viewEmployeeEvaluations();

                        case 3 -> {
                            requireEvaluationManager();
                            createWeeklyEvaluation();
                        }

                        case 4 -> {
                            requireEvaluationManager();
                            approveEvaluation();
                        }

                        case 5 -> {
                            requireEvaluationManager();
                            rejectEvaluation();
                        }

                        case 0 -> {
                            return;
                        }

                        default -> System.out.println("Invalid option.");
                    }
                } else {
                    switch (choice) {
                        case 1 -> viewMyEvaluations();
                        case 0 -> {
                            return;
                        }
                        default -> System.out.println("Invalid option.");
                    }
                }
            } catch (IllegalArgumentException | IllegalStateException exception) {
                System.out.println("\nOperation failed: " + exception.getMessage());
            }
        }
    }

    private void viewAllEvaluations() {
        List<Evaluation> evaluations = context.getEvaluationService()
                .getAllEvaluations();

        printEvaluationTable(evaluations);
    }

    private void viewEmployeeEvaluations() {
        String employeeId = readText("Enter employee ID: ");

        WarehouseStaff employee = findWarehouseStaff(employeeId);

        if (employee == null) {
            System.out.println("Warehouse staff member not found.");
            return;
        }

        List<Evaluation> evaluations = context.getEvaluationService()
                .getEmployeeEvaluations(employee.getId());

        printEvaluationTable(evaluations);
    }

    private void viewMyEvaluations() {
        List<Evaluation> evaluations = context.getEvaluationService()
                .getEmployeeEvaluations(currentOperator.getId());

        printEvaluationTable(evaluations);
    }

    private void printEvaluationTable(List<Evaluation> evaluations) {
        System.out.println("\n========== EVALUATION RECORDS ==========");

        if (evaluations.isEmpty()) {
            System.out.println("No evaluation records found.");
            return;
        }

        System.out.printf(
                "%-38s %-12s %-12s %-12s %-12s %-12s %-18s%n",
                "EVALUATION ID",
                "EMPLOYEE",
                "WEEK START",
                "PERFORMANCE",
                "PRODUCTIVITY",
                "FINAL SCORE",
                "STATUS");

        System.out.println(
                "--------------------------------------------------------------------------------------------------------------------------------");

        for (Evaluation evaluation : evaluations) {
            System.out.printf(
                    "%-38s %-12s %-12s %-12s %-12s %-12s %-18s%n",
                    evaluation.getEvaluationId(),
                    evaluation.getEmployeeId(),
                    evaluation.getWeekStart(),
                    evaluation.getPerformanceScore(),
                    evaluation.getProductivityScore(),
                    evaluation.getFinalScore(),
                    evaluation.getStatus());
        }

        System.out.println("\nTotal evaluations: " + evaluations.size());
    }

    private void createWeeklyEvaluation() {
        requireEvaluationManager();

        System.out.println("\n========== CREATE WEEKLY EVALUATION ==========");

        String employeeId = readText("Employee ID: ");

        WarehouseStaff employee = findWarehouseStaff(employeeId);

        if (employee == null) {
            System.out.println("Warehouse staff member not found.");
            return;
        }

        if (!employee.isActive()) {
            System.out.println("Cannot evaluate an inactive employee.");
            return;
        }

        LocalDate weekStart = readDate("Week starting Monday (yyyy-MM-dd): ");

        if (weekStart.getDayOfWeek() != DayOfWeek.MONDAY) {
            System.out.println("The evaluation week must start on Monday.");
            return;
        }

        System.out.println("Week ending: " + weekStart.plusDays(6));

        BigDecimal performanceScore = readEvaluationScore("Performance score (0-100): ");

        BigDecimal productivityScore = readEvaluationScore("Productivity score (0-100): ");

        Evaluation evaluation = context.getEvaluationService()
                .createEvaluation(
                        employee,
                        weekStart,
                        performanceScore,
                        productivityScore,
                        currentOperator);

        System.out.println("\nEvaluation created successfully.");
        printEvaluationDetails(evaluation);

        saveAfterEvaluationChange();
    }

    private BigDecimal readEvaluationScore(String prompt) {
        while (true) {
            BigDecimal score = readBigDecimal(prompt);

            if (score.compareTo(BigDecimal.ZERO) >= 0
                    && score.compareTo(BigDecimal.valueOf(100)) <= 0) {
                return score;
            }

            System.out.println("Score must be between 0 and 100.");
        }
    }

    private void approveEvaluation() {
        requireEvaluationManager();

        System.out.println("\n========== APPROVE EVALUATION ==========");

        String evaluationId = readText("Evaluation ID: ");

        Evaluation existing = context.getEvaluationService()
                .findById(evaluationId);

        if (existing == null) {
            System.out.println("Evaluation not found.");
            return;
        }

        printEvaluationDetails(existing);

        if (existing.getStatus() != EvaluationStatus.PENDING_REVIEW) {
            System.out.println("This evaluation has already been reviewed.");
            return;
        }

        String comment = readOptionalText("Approval comment (optional): ");

        Evaluation approved = context.getEvaluationService()
                .approveEvaluation(
                        evaluationId,
                        currentOperator,
                        comment);

        System.out.println("\nEvaluation approved successfully.");
        printEvaluationDetails(approved);

        saveAfterEvaluationChange();
    }

    private void rejectEvaluation() {
        requireEvaluationManager();

        System.out.println("\n========== REJECT EVALUATION ==========");

        String evaluationId = readText("Evaluation ID: ");

        Evaluation existing = context.getEvaluationService()
                .findById(evaluationId);

        if (existing == null) {
            System.out.println("Evaluation not found.");
            return;
        }

        printEvaluationDetails(existing);

        if (existing.getStatus() != EvaluationStatus.PENDING_REVIEW) {
            System.out.println("This evaluation has already been reviewed.");
            return;
        }

        String reason = readText("Rejection reason: ");

        Evaluation rejected = context.getEvaluationService()
                .rejectEvaluation(
                        evaluationId,
                        currentOperator,
                        reason);

        System.out.println("\nEvaluation rejected successfully.");
        printEvaluationDetails(rejected);

        saveAfterEvaluationChange();
    }

    private void printEvaluationDetails(Evaluation evaluation) {
        System.out.println("\n========== EVALUATION DETAILS ==========");

        System.out.println("Evaluation ID: " + evaluation.getEvaluationId());
        System.out.println("Employee ID: " + evaluation.getEmployeeId());

        System.out.println(
                "Evaluation period: "
                        + evaluation.getWeekStart()
                        + " to "
                        + evaluation.getWeekEnd());

        System.out.println(
                "Performance score: " + evaluation.getPerformanceScore());

        System.out.println(
                "Productivity score: " + evaluation.getProductivityScore());

        System.out.println(
                "Attendance score: " + evaluation.getAttendanceScore());

        System.out.println(
                "Final score: " + evaluation.getFinalScore());

        System.out.println("Evaluated by: " + evaluation.getEvaluatedByUserId());
        System.out.println("Created at: " + evaluation.getCreatedAt());
        System.out.println("Status: " + evaluation.getStatus());

        if (evaluation.getReviewedByUserId() != null) {
            System.out.println(
                    "Reviewed by: " + evaluation.getReviewedByUserId());

            System.out.println(
                    "Reviewed at: " + evaluation.getReviewedAt());

            System.out.println(
                    "Review comment: " + evaluation.getReviewComment());
        }
    }

    private void saveAfterEvaluationChange() {
        try {
            var snapshot = persistence.save();

            System.out.println("Evaluation data saved successfully.");
            System.out.println("Snapshot: " + snapshot);

        } catch (IOException exception) {
            System.out.println(
                    "\nWARNING: Evaluation changed in memory but could not be saved.");

            System.out.println("Reason: " + exception.getMessage());
            System.out.println("Use Save Data to retry.");
        }
    }

    private void viewAllAttendance() {
        requireAttendanceManager();

        List<AttendanceRecord> records = context.getAttendanceService().getAllRecords();

        printAttendanceRecords(records);
    }

    private void viewMyAttendance() {
        List<AttendanceRecord> records = context.getAttendanceService().getEmployeeRecords(
                currentOperator.getId(),
                LocalDate.MIN,
                LocalDate.MAX);

        printAttendanceRecords(records);
    }

    private void viewEmployeeAttendance() {
        requireAttendanceManager();

        String employeeId = readText("Enter employee ID: ");

        WarehouseStaff employee = findWarehouseStaff(employeeId);

        if (!(employee instanceof WarehouseStaff)) {
            System.out.println("Warehouse staff member not found.");
            return;
        }

        LocalDate startDate = readDate("Start date (yyyy-MM-dd): ");
        LocalDate endDate = readDate("End date (yyyy-MM-dd): ");

        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException(
                    "Start date cannot be after end date.");
        }

        List<AttendanceRecord> records = context.getAttendanceService().getEmployeeRecords(
                employee.getId(), startDate, endDate);

        printAttendanceRecords(records);
    }

    private void recordAttendance() {
        requireAttendanceManager();

        String employeeId = readText("Enter employee ID: ");

        WarehouseStaff employee = findWarehouseStaff(employeeId);

        if (!(employee instanceof WarehouseStaff)) {
            System.out.println("Warehouse staff member not found.");
            return;
        }

        if (!employee.isActive()) {
            System.out.println("Cannot record new attendance for an inactive employee.");
            return;
        }

        LocalDate date = readDate("Attendance date (yyyy-MM-dd): ");
        AttendanceStatus status = readAttendanceStatus();
        String notes = readOptionalText("Notes (optional): ");

        context.getAttendanceService().recordAttendance(
                employee.getId(),
                date,
                status,
                currentOperator.getId(),
                notes);

        System.out.println("\nAttendance recorded successfully.");
        saveAfterAttendanceChange();
    }

    private void updateAttendance() {
        requireAttendanceManager();

        String employeeId = readText("Enter employee ID: ");
        WarehouseStaff employee = findWarehouseStaff(employeeId);

        if (!(employee instanceof WarehouseStaff)) {
            System.out.println("Warehouse staff member not found.");
            return;
        }

        LocalDate date = readDate("Attendance date (yyyy-MM-dd): ");

        AttendanceRecord existing = context.getAttendanceService()
                .findAttendance(employee.getId(), date);

        if (existing == null) {
            System.out.println("No attendance record exists for that employee and date.");
            return;
        }

        System.out.println("\nCurrent status: " + existing.getStatus());

        AttendanceStatus newStatus = readAttendanceStatus();
        String notes = readOptionalText("Updated notes (optional): ");

        context.getAttendanceService().updateAttendance(
                employee.getId(),
                date,
                newStatus,
                currentOperator.getId(),
                notes);

        System.out.println("\nAttendance updated successfully.");
        saveAfterAttendanceChange();
    }

    private void printAttendanceRecords(List<AttendanceRecord> records) {
        if (records.isEmpty()) {
            System.out.println("\nNo attendance records found.");
            return;
        }

        System.out.println("\n========== ATTENDANCE RECORDS ==========");

        System.out.printf(
                "%-12s %-12s %-16s %6s %-10s %-12s %s%n",
                "EMPLOYEE",
                "DATE",
                "STATUS",
                "CREDIT",
                "RECORDER",
                "RECORD ID",
                "NOTES");

        System.out.println("-".repeat(105));

        for (AttendanceRecord record : records) {
            System.out.printf(
                    "%-12s %-12s %-16s %5s%% %-10s %-12s %s%n",
                    truncate(record.getEmployeeId(), 12),
                    record.getAttendanceDate(),
                    record.getStatus(),
                    record.getStatus().getAttendanceCredit(),
                    truncate(record.getRecordedByUserId(), 10),
                    truncate(record.getRecordId(), 12),
                    truncate(record.getNotes(), 25));
        }

        System.out.println("-".repeat(105));
        System.out.println("Total records: " + records.size());
    }

    private void inventoryMenu() {

        boolean managerAccess = canManageInventory();

        while (true) {

            System.out.println("\n========== INVENTORY MANAGEMENT ==========");

            System.out.println("1. View all products");
            System.out.println("2. Search products");

            if (managerAccess) {
                System.out.println("3. Add product");
                System.out.println("4. Update product details");
                System.out.println("5. Activate / Deactivate product");
                System.out.println("6. Receive stock");
            }

            System.out.println("7. Issue stock");

            if (managerAccess) {
                System.out.println("8. Delete product");
            }

            System.out.println("9. View stock transaction history");
            System.out.println("0. Back to main menu");

            int choice = readInt("\nSelect an option: ");

            try {
                switch (choice) {
                    case 1 -> showInventory();

                    case 2 -> searchProducts();

                    case 3 -> {
                        requireInventoryManager();
                        addProduct();
                    }

                    case 4 -> {
                        requireInventoryManager();
                        updateProduct();
                    }

                    case 5 -> {
                        requireInventoryManager();
                        updateProductStatus();
                    }

                    case 6 -> {
                        requireInventoryManager();
                        receiveStock();
                    }

                    case 7 -> issueStock();

                    case 8 -> {
                        requireInventoryManager();
                        deleteProduct();
                    }

                    case 9 -> showTransactionHistory();

                    case 0 -> {
                        return;
                    }

                    default -> System.out.println("Invalid option.");
                }

            } catch (IllegalArgumentException
                    | IllegalStateException exception) {

                System.out.println(
                        "\nOperation failed: " + exception.getMessage());
            }
        }
    }

    private void requireInventoryManager() {

        if (!canManageInventory()) {
            throw new IllegalStateException(
                    "Only administrators and warehouse managers "
                            + "can perform this operation.");
        }
    }

    private void showInventory() {

        List<Product> products = context.getInventoryService()
                .getAllProducts();

        System.out.println("\n========== INVENTORY ==========");

        printProducts(products);
    }

    private void printProducts(List<Product> products) {

        if (products.isEmpty()) {
            System.out.println("No products found.");
            return;
        }

        List<Product> sortedProducts = products.stream()
                .sorted(Comparator.comparing(Product::getId))
                .toList();

        System.out.printf(
                "%-14s %-22s %-16s %10s %10s %12s %10s%n",
                "PRODUCT ID",
                "NAME",
                "CATEGORY",
                "PRICE",
                "QUANTITY",
                "REORDER AT",
                "STATUS");

        System.out.println(
                "--------------------------------------------------------------------------------------");

        for (Product product : sortedProducts) {

            System.out.printf(
                    "%-14s %-22s %-16s %10s %10d %12d %10s%n",
                    truncate(product.getId(), 14),
                    truncate(product.getName(), 22),
                    truncate(product.getCategory(), 16),
                    product.getUnitPrice(),
                    product.getQuantity(),
                    product.getReorderLevel(),
                    product.isActive() ? "ACTIVE" : "INACTIVE");

            if (product.isActive() && product.isLowStock()) {
                System.out.println(
                        "  WARNING: Low stock for " + product.getName());
            }
        }

        System.out.println("\nTotal products: " + products.size());
    }

    private void searchProducts() {

        System.out.println("\n========== PRODUCT SEARCH ==========");
        System.out.println("1. Search by product name");
        System.out.println("2. Search by category");

        int choice = readInt("Select search type: ");

        List<Product> results;

        switch (choice) {

            case 1 -> {
                String name = readText("Enter product name: ");

                results = context.getInventoryService()
                        .searchProductsByName(name);
            }

            case 2 -> {
                String category = readText("Enter category: ");

                results = context.getInventoryService()
                        .searchProductsByCategory(category);
            }

            default -> {
                System.out.println("Invalid search option.");
                return;
            }
        }

        System.out.println("\n========== SEARCH RESULTS ==========");
        printProducts(results);
    }

    private void addProduct() {

        requireInventoryManager();

        System.out.println("\n========== ADD PRODUCT ==========");

        String id = readText("Product ID: ");
        String name = readText("Product name: ");
        String category = readText("Category: ");

        BigDecimal unitPrice = readBigDecimal("Unit price: ");

        int reorderLevel = readInt("Reorder level: ");

        Product product = new Product(
                id,
                name,
                category,
                unitPrice,
                0,
                reorderLevel);

        context.getInventoryService().addProduct(product);

        System.out.println("\nProduct added successfully.");
        System.out.println("Product ID: " + product.getId());
        System.out.println("Initial stock: 0");
        System.out.println("Use Receive Stock to add inventory.");
    }

    private void updateProduct() {

        requireInventoryManager();

        System.out.println("\n========== UPDATE PRODUCT ==========");

        String productId = readText("Product ID: ");

        Product existing = context.getInventoryService()
                .findProductById(productId);

        if (existing == null) {
            System.out.println("Product not found.");
            return;
        }

        System.out.println("\nCurrent product details:");
        printProducts(List.of(existing));

        System.out.println("\nEnter updated details:");

        String name = readText("New name: ");
        String category = readText("New category: ");

        BigDecimal unitPrice = readBigDecimal("New unit price: ");

        int reorderLevel = readInt("New reorder level: ");

        Product updated = context.getInventoryService().updateProduct(
                productId,
                name,
                category,
                unitPrice,
                reorderLevel);

        System.out.println("\nProduct updated successfully.");
        printProducts(List.of(updated));
    }

    private void updateProductStatus() {

        requireInventoryManager();

        System.out.println("\n========== PRODUCT STATUS ==========");

        String productId = readText("Product ID: ");

        Product product = context.getInventoryService()
                .findProductById(productId);

        if (product == null) {
            System.out.println("Product not found.");
            return;
        }

        System.out.println(
                "Current status: "
                        + (product.isActive() ? "ACTIVE" : "INACTIVE"));

        System.out.println("1. Activate");
        System.out.println("2. Deactivate");

        int choice = readInt("Select new status: ");

        boolean newStatus;

        if (choice == 1) {
            newStatus = true;
        } else if (choice == 2) {
            newStatus = false;
        } else {
            System.out.println("Invalid option.");
            return;
        }

        context.getInventoryService().updateProductStatus(
                productId,
                newStatus);

        System.out.println(
                "\nProduct status updated to "
                        + (newStatus ? "ACTIVE" : "INACTIVE"));
    }

    private void receiveStock() {

        requireInventoryManager();

        System.out.println("\n========== RECEIVE STOCK ==========");

        String productId = readText("Product ID: ");

        int quantity = readInt("Quantity received: ");

        String reference = readReference();

        var receipt = context.getInventoryService().receiveStock(
                productId,
                quantity,
                currentOperator.getId(),
                reference);

        System.out.println("\nStock received successfully.");
        System.out.println("Transaction ID: " + receipt.getTransactionId());

        Product updated = context.getInventoryService()
                .findProductById(productId);

        System.out.println("Updated stock: " + updated.getQuantity());
    }

    private void issueStock() {

        System.out.println("\n========== ISSUE STOCK ==========");

        String productId = readText("Product ID: ");

        int quantity = readInt("Quantity to issue: ");

        String reference = readReference();

        var issue = context.getInventoryService().issueStock(
                productId,
                quantity,
                currentOperator.getId(),
                reference);

        System.out.println("\nStock issued successfully.");
        System.out.println("Transaction ID: " + issue.getTransactionId());

        Product updated = context.getInventoryService()
                .findProductById(productId);

        System.out.println("Remaining stock: " + updated.getQuantity());
    }

    private void deleteProduct() {

        requireInventoryManager();

        System.out.println("\n========== DELETE PRODUCT ==========");

        String productId = readText("Product ID: ");

        Product product = context.getInventoryService()
                .findProductById(productId);

        if (product == null) {
            System.out.println("Product not found.");
            return;
        }

        printProducts(List.of(product));

        System.out.println(
                "\nA product can only be deleted when its stock is zero "
                        + "and it has no transaction history.");

        String confirmation = readText(
                "Type DELETE to confirm: ");

        if (!confirmation.equals("DELETE")) {
            System.out.println("Deletion cancelled.");
            return;
        }

        boolean deleted = context.getInventoryService()
                .deleteProduct(productId);

        if (deleted) {
            System.out.println("Product deleted successfully.");
        } else {
            System.out.println(
                    "Product cannot be deleted because it has stock "
                            + "or transaction history.");
            System.out.println(
                    "Consider deactivating it instead.");
        }
    }

    private String readText(String prompt) {

        while (true) {

            System.out.print(prompt);

            String value = scanner.nextLine().trim();

            if (!value.isBlank()) {
                return value;
            }

            System.out.println("This field cannot be empty.");
        }
    }

    private String readReference() {

        System.out.print("Reference (optional, press Enter to skip): ");

        String reference = scanner.nextLine().trim();

        return reference.isEmpty() ? "-" : reference;
    }

    private BigDecimal readBigDecimal(String prompt) {

        while (true) {

            System.out.print(prompt);

            String input = scanner.nextLine().trim();

            try {
                return new BigDecimal(input);
            } catch (NumberFormatException exception) {
                System.out.println(
                        "Enter a valid decimal number, e.g. 12.50.");
            }
        }
    }

    private LocalDate readDate(String prompt) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();

            try {
                return LocalDate.parse(input);
            } catch (DateTimeParseException exception) {
                System.out.println(
                        "Invalid date. Please use yyyy-MM-dd (e.g. 2026-12-28).");
            }
        }
    }

    private AttendanceStatus readAttendanceStatus() {
        while (true) {
            System.out.println("\nSelect attendance status:");
            System.out.println("1. PRESENT");
            System.out.println("2. LATE");
            System.out.println("3. ABSENT");
            System.out.println("4. APPROVED_LEAVE");

            int choice = readInt("Select status: ");

            switch (choice) {
                case 1:
                    return AttendanceStatus.PRESENT;
                case 2:
                    return AttendanceStatus.LATE;
                case 3:
                    return AttendanceStatus.ABSENT;
                case 4:
                    return AttendanceStatus.APPROVED_LEAVE;
                default:
                    System.out.println("Invalid status selection.");
            }
        }
    }

    private String readOptionalText(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }

    private boolean isAdministrator() {
        return currentOperator instanceof Admin;
    }

    private void userManagementMenu() {

        while (true) {
            System.out.println("\n========== USER MANAGEMENT ==========");
            System.out.println("Current operator: "
                    + currentOperator.getName()
                    + " (" + currentOperator.getRole() + ")");
            System.out.println("1. View all users");
            System.out.println("2. Search users");

            if (isAdministrator()) {
                System.out.println("3. Add user");
                System.out.println("4. Update user details");
                System.out.println("5. Activate / Deactivate user");
                System.out.println("6. Delete user");
            }

            System.out.println("0. Back");

            int choice = readInt("\nSelect an option: ");

            try {
                switch (choice) {
                    case 1 -> showUsers();
                    case 2 -> searchUsers();

                    case 3 -> {
                        requireAdministrator();
                        addUser();
                    }

                    case 4 -> {
                        requireAdministrator();
                        updateUser();
                    }

                    case 5 -> {
                        requireAdministrator();
                        changeUserStatus();
                    }

                    case 6 -> {
                        requireAdministrator();
                        deleteUser();
                    }

                    case 0 -> {
                        return;
                    }

                    default -> System.out.println(
                            "Invalid option. Please try again.");
                }

            } catch (IllegalArgumentException
                    | IllegalStateException
                    | NoSuchElementException exception) {

                System.out.println(
                        "\nOperation failed: " + exception.getMessage());
            }
        }
    }

    private void requireAdministrator() {
        if (!isAdministrator()) {
            throw new IllegalStateException(
                    "Only administrators can manage user accounts.");
        }
    }

    private void searchUsers() {

        System.out.println("\n========== SEARCH USERS ==========");
        System.out.println("1. Search by name");
        System.out.println("2. Search by role");

        int choice = readInt("Select search type: ");

        List<User> results;

        switch (choice) {
            case 1 -> {
                String name = readText("Enter name: ");
                results = context.getUserService().searchByName(name);
            }

            case 2 -> {
                System.out.println("Roles: ADMIN, MANAGER, STAFF");
                String role = readText("Enter role: ");
                results = context.getUserService().searchByRole(role);
            }

            default -> {
                System.out.println("Invalid search type.");
                return;
            }
        }

        if (results.isEmpty()) {
            System.out.println("No matching users found.");
            return;
        }

        printUserTable(results);
    }

    private void printUserTable(List<User> users) {

        System.out.printf(
                "%-14s %-24s %-32s %-12s %-10s%n",
                "USER ID", "NAME", "EMAIL", "ROLE", "STATUS");

        System.out.println(
                "------------------------------------------------------------------------------------------");

        for (User user : users) {
            System.out.printf(
                    "%-14s %-24s %-32s %-12s %-10s%n",
                    user.getId(),
                    truncate(user.getName(), 24),
                    truncate(user.getEmail(), 32),
                    user.getRole(),
                    user.isActive() ? "ACTIVE" : "INACTIVE");
        }

        System.out.println("\nMatching users: " + users.size());
    }

    private void addUser() {

        System.out.println("\n========== ADD USER ==========");
        System.out.println("1. Administrator");
        System.out.println("2. Warehouse Manager");
        System.out.println("3. Warehouse Staff");

        int roleChoice = readInt("Select user role: ");

        String id = readText("User ID: ");
        String name = readText("Full name: ");
        String email = readText("Email address: ");

        User user;

        switch (roleChoice) {
            case 1 -> user = new Admin(id, name, email);
            case 2 -> user = new WarehouseManager(id, name, email);
            case 3 -> user = new WarehouseStaff(id, name, email);

            default -> {
                System.out.println("Invalid role selection.");
                return;
            }
        }

        context.getUserService().addUser(user);

        System.out.println("\nUser created successfully.");
        System.out.println("ID: " + user.getId());
        System.out.println("Role: " + user.getRole());

        saveAfterUserChange();
    }

    private void updateUser() {

        System.out.println("\n========== UPDATE USER ==========");

        String id = readText("User ID: ");

        User user = context.getUserService().findById(id);

        System.out.println("Current name: " + user.getName());
        System.out.println("Current email: " + user.getEmail());

        String name = readText("New name: ");
        String email = readText("New email: ");

        context.getUserService().updateUser(id, name, email);

        System.out.println("\nUser details updated successfully.");

        saveAfterUserChange();
    }

    private void changeUserStatus() {

        System.out.println("\n========== CHANGE USER STATUS ==========");

        String id = readText("User ID: ");

        User user = context.getUserService().findById(id);

        if (id.equals(currentOperator.getId())) {
            throw new IllegalStateException(
                    "You cannot deactivate your own active session.");
        }

        boolean newStatus = !user.isActive();

        if (!newStatus && user instanceof Admin
                && isLastActiveAdministrator(id)) {
            throw new IllegalStateException(
                    "Cannot deactivate the last active administrator.");
        }

        System.out.println("User: " + user.getName());
        System.out.println("Current status: "
                + (user.isActive() ? "ACTIVE" : "INACTIVE"));
        System.out.println("New status: "
                + (newStatus ? "ACTIVE" : "INACTIVE"));

        String confirmation = readText("Type YES to confirm: ");

        if (!confirmation.equals("YES")) {
            System.out.println("Status change cancelled.");
            return;
        }

        context.getUserService().updateUserStatus(id, newStatus);

        System.out.println("\nUser status updated successfully.");

        saveAfterUserChange();
    }

    private void deleteUser() {

        System.out.println("\n========== DELETE USER ==========");

        String id = readText("User ID: ");

        User user = context.getUserService().findById(id);

        if (id.equals(currentOperator.getId())) {
            throw new IllegalStateException(
                    "You cannot delete your currently active account.");
        }

        if (user instanceof Admin
                && user.isActive()
                && isLastActiveAdministrator(id)) {
            throw new IllegalStateException(
                    "Cannot delete the last active administrator.");
        }

        System.out.println("\nAccount to be deleted:");
        System.out.println("ID: " + user.getId());
        System.out.println("Name: " + user.getName());
        System.out.println("Role: " + user.getRole());
        System.out.println("Status: "
                + (user.isActive() ? "ACTIVE" : "INACTIVE"));

        String confirmation = readText(
                "\nType DELETE to permanently delete this user: ");

        if (!confirmation.equals("DELETE")) {
            System.out.println("Deletion cancelled.");
            return;
        }

        context.getUserManagementService().deleteUser(id);

        System.out.println("\nUser deleted successfully.");

        saveAfterUserChange();
    }

    private boolean isLastActiveAdministrator(String excludedUserId) {

        long activeAdministrators = context.getUserService()
                .getAllUsers()
                .stream()
                .filter(user -> user instanceof Admin)
                .filter(User::isActive)
                .filter(user -> !user.getId().equals(excludedUserId))
                .count();

        return activeAdministrators == 0;
    }

    private void saveAfterUserChange() {

        try {
            var snapshot = persistence.save();

            System.out.println("Changes saved successfully.");
            System.out.println("Snapshot: " + snapshot);

        } catch (IOException exception) {
            System.out.println(
                    "\nWARNING: Changes were made but could not be saved.");
            System.out.println("Reason: " + exception.getMessage());
            System.out.println(
                    "Use Save Data from the main menu before exiting.");
        }
    }

    private void saveAfterAttendanceChange() {
        try {
            persistence.save();
            System.out.println("Attendance changes saved successfully.");
        } catch (IOException exception) {
            System.out.println(
                    "Warning: Attendance changed in memory but could not be saved: "
                            + exception.getMessage());
        }
    }

    private void showUsers() {

        List<User> users = context.getUserService().getAllUsers();

        System.out.println("\n========== USER DIRECTORY ==========");

        if (users.isEmpty()) {
            System.out.println("No users found.");
            return;
        }

        printUserTable(users);
    }

    private void showTransactionHistory() {

        List<StockTransaction> transactions = context.getInventoryService().getAllTransactions();

        System.out.println("\n========== STOCK TRANSACTION HISTORY ==========");

        if (transactions.isEmpty()) {
            System.out.println("No stock transactions found.");
            return;
        }

        System.out.printf(
                "%-38s %-12s %-18s %10s %-24s%n",
                "TRANSACTION ID",
                "TYPE",
                "PRODUCT ID",
                "QUANTITY",
                "PERFORMED BY");

        System.out.println(
                "------------------------------------------------------------------------------------------");

        for (StockTransaction transaction : transactions) {
            System.out.printf(
                    "%-38s %-12s %-18s %10d %-24s%n",
                    truncate(transaction.getTransactionId(), 38),
                    transaction.getTransactionType(),
                    transaction.getProductId(),
                    transaction.getQuantity(),
                    transaction.getPerformedByUserId());

            System.out.println(
                    "  Date: " + transaction.getTimestamp()
                            + " | Reference: " + transaction.getReference());
        }

        System.out.println(
                "\nTotal transactions: " + transactions.size());
    }

    private void saveData() {

        try {
            var snapshot = persistence.save();

            System.out.println("\nData saved successfully.");
            System.out.println("Snapshot: " + snapshot);

        } catch (IOException exception) {
            System.out.println("\nUnable to save application data.");
            System.out.println("Reason: " + exception.getMessage());
        }
    }

    private void switchOperator() {

        if (selectOperator()) {
            System.out.println(
                    "Operator changed successfully.");
        } else {
            System.out.println(
                    "Operator selection cancelled.");
        }
    }

    private void exitApplication() {

        while (true) {
            System.out.println("\nSave application data before exiting?");
            System.out.println("1. Save and exit");
            System.out.println("2. Exit without saving");
            System.out.println("3. Return to main menu");

            int choice = readInt("Select an option: ");

            switch (choice) {
                case 1 -> {
                    try {
                        var snapshot = persistence.save();

                        System.out.println(
                                "\nFinal snapshot saved: " + snapshot);
                        System.out.println(
                                "WMS shut down successfully.");

                        running = false;
                        return;

                    } catch (IOException exception) {
                        System.out.println(
                                "\nSave failed: " + exception.getMessage());
                        System.out.println(
                                "Your current session is still running.");
                    }
                }

                case 2 -> {
                    System.out.println(
                            "\nExiting without saving current changes.");
                    running = false;
                    return;
                }

                case 3 -> {
                    return;
                }

                default -> System.out.println(
                        "Invalid option. Please try again.");
            }
        }
    }

    private int readInt(String prompt) {

        while (true) {
            System.out.print(prompt);

            String input = scanner.nextLine().trim();

            try {
                return Integer.parseInt(input);
            } catch (NumberFormatException exception) {
                System.out.println(
                        "Please enter a valid whole number.");
            }
        }
    }

    private String truncate(String value, int maxLength) {

        if (value.length() <= maxLength) {
            return value;
        }

        return value.substring(0, maxLength - 3) + "...";
    }

    private void calculateAttendanceScore() {
        requireAttendanceManager();

        String employeeId = readText("Enter employee ID: ");

        WarehouseStaff employee = findWarehouseStaff(employeeId);

        if (!(employee instanceof WarehouseStaff)) {
            System.out.println("Warehouse staff member not found.");
            return;
        }

        calculateAndDisplayAttendanceScore(employee.getId());
    }

    private void calculateMyAttendanceScore() {
        calculateAndDisplayAttendanceScore(currentOperator.getId());
    }

    private void calculateAndDisplayAttendanceScore(String employeeId) {
        LocalDate startDate = readDate("Start date (yyyy-MM-dd): ");
        LocalDate endDate = readDate("End date (yyyy-MM-dd): ");

        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException(
                    "Start date cannot be after end date.");
        }

        double score = context.getAttendanceService()
                .calculateAttendanceScore(employeeId, startDate, endDate);

        System.out.println("\n========== ATTENDANCE SCORE ==========");
        System.out.println("Employee ID: " + employeeId);
        System.out.println("Period: " + startDate + " to " + endDate);
        System.out.printf("Attendance score: %.2f%%%n", score);
    }

    private WarehouseStaff findWarehouseStaff(String employeeId) {
        return context.getUserService()
                .getAllUsers()
                .stream()
                .filter(user -> user.getId().equalsIgnoreCase(employeeId))
                .filter(WarehouseStaff.class::isInstance)
                .map(WarehouseStaff.class::cast)
                .findFirst()
                .orElse(null);
    }
}
