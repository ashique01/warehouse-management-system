package com.wms.ui.console;

import com.wms.ApplicationContext;
import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;
import com.wms.service.ReportService;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Scanner;

public final class ReportConsoleUI {

    private final ReportService reportService;
    private final Scanner scanner;

    public ReportConsoleUI(
            ApplicationContext context,
            Scanner scanner
    ) {
        this.scanner = scanner;

        this.reportService = new ReportService(
                context.getUserService(),
                context.getInventoryService(),
                context.getAttendanceService(),
                context.getEvaluationService(),
                context.getPointsService(),
                context.getDataDirectory()
        );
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
                boolean exit = currentOperator instanceof WarehouseStaff
                        ? handleStaffChoice(choice, currentOperator)
                        : handleManagerChoice(choice);

                if (exit) {
                    return;
                }
            } catch (IllegalArgumentException
                    | IllegalStateException exception) {
                System.out.println(
                        "\nReport operation failed: "
                                + exception.getMessage());
            }
        }
    }

    private void printMenu(User operator) {
        System.out.println("\n========== REPORT MANAGEMENT ==========");

        if (operator instanceof WarehouseStaff) {
            System.out.println("1. My Attendance Report");
            System.out.println("2. My Evaluation Report");
            System.out.println("3. My Points Report");
        } else {
            System.out.println("1. Inventory Report");
            System.out.println("2. Low Stock Report");
            System.out.println("3. Stock Transaction Report");
            System.out.println("4. Employee Report");
            System.out.println("5. Attendance Report");
            System.out.println("6. Evaluation Report");
            System.out.println("7. Points Report");
        }

        System.out.println("0. Back");
        System.out.println("========================================");
    }

    private boolean handleManagerChoice(int choice) {
        switch (choice) {
            case 1 -> generateReport(
                    "inventory_report",
                    reportService.inventoryReport());

            case 2 -> generateReport(
                    "low_stock_report",
                    reportService.lowStockReport());

            case 3 -> {
                LocalDate[] range = readDateRange();
                generateReport(
                        "stock_transactions",
                        reportService.stockTransactionReport(
                                range[0], range[1]));
            }

            case 4 -> generateReport(
                    "employee_report",
                    reportService.employeeReport());

            case 5 -> {
                LocalDate[] range = readDateRange();
                generateReport(
                        "attendance_report",
                        reportService.attendanceReport(
                                range[0], range[1]));
            }

            case 6 -> {
                LocalDate[] range = readDateRange();
                generateReport(
                        "evaluation_report",
                        reportService.evaluationReport(
                                range[0], range[1]));
            }

            case 7 -> {
                LocalDate[] range = readDateRange();
                generateReport(
                        "points_report",
                        reportService.pointsReport(
                                range[0], range[1]));
            }

            case 0 -> {
                return true;
            }

            default -> System.out.println("Invalid option.");
        }

        return false;
    }

    private boolean handleStaffChoice(int choice, User employee) {
        switch (choice) {
            case 1 -> {
                LocalDate[] range = readDateRange();
                generateReport(
                        "my_attendance_" + employee.getId(),
                        reportService.employeeAttendanceReport(
                                employee, range[0], range[1]));
            }

            case 2 -> {
                LocalDate[] range = readDateRange();
                generateReport(
                        "my_evaluations_" + employee.getId(),
                        reportService.employeeEvaluationReport(
                                employee, range[0], range[1]));
            }

            case 3 -> {
                LocalDate[] range = readDateRange();
                generateReport(
                        "my_points_" + employee.getId(),
                        reportService.employeePointsReport(
                                employee, range[0], range[1]));
            }

            case 0 -> {
                return true;
            }

            default -> System.out.println("Invalid option.");
        }

        return false;
    }

    private void generateReport(
            String reportName,
            List<List<String>> rows
    ) {
        System.out.println("\n========== REPORT RESULTS ==========");

        if (rows.isEmpty()) {
            System.out.println("No report data available.");
            return;
        }

        List<String> header = rows.get(0);
        System.out.println(String.join(" | ", header));

        System.out.println("-".repeat(
                Math.min(150, Math.max(30,
                        String.join(" | ", header).length()))));

        if (rows.size() == 1) {
            System.out.println("No records found for this report.");
        } else {
            for (int i = 1; i < rows.size(); i++) {
                System.out.println(String.join(" | ", rows.get(i)));
            }
        }

        System.out.println("-------------------------------------");
        System.out.println("Total records: " + (rows.size() - 1));

        if (!confirmExport()) {
            return;
        }

        String timestamp = LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));

        try {
            var exportedFile = reportService.exportCsv(
                    reportName + "_" + timestamp,
                    rows
            );

            System.out.println("\nCSV report exported successfully.");
            System.out.println("File: " + exportedFile);

        } catch (IOException exception) {
            System.out.println("\nCSV export failed.");
            System.out.println("Reason: " + exception.getMessage());
        }
    }

    private boolean confirmExport() {
        while (true) {
            System.out.print("Export this report to CSV? (Y/N): ");
            String answer = scanner.nextLine().trim();

            if (answer.equalsIgnoreCase("Y")) {
                return true;
            }

            if (answer.equalsIgnoreCase("N")) {
                return false;
            }

            System.out.println("Please enter Y or N.");
        }
    }

    private LocalDate[] readDateRange() {
        while (true) {
            LocalDate startDate = readDate(
                    "Start date (yyyy-MM-dd): ");

            LocalDate endDate = readDate(
                    "End date (yyyy-MM-dd): ");

            if (!startDate.isAfter(endDate)) {
                return new LocalDate[]{startDate, endDate};
            }

            System.out.println(
                    "Start date cannot be after end date. Try again.");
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
                        "Invalid date. Use yyyy-MM-dd.");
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
                        "Enter a valid whole number.");
            }
        }
    }
}
