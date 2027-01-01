package com.wms.service;

import com.wms.model.attendance.AttendanceRecord;
import com.wms.model.evaluation.Evaluation;
import com.wms.model.inventory.Product;
import com.wms.model.points.PointsTransaction;
import com.wms.model.transaction.StockTransaction;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseStaff;
import com.wms.persistence.CsvUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

public final class ReportService {

    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final UserService userService;
    private final InventoryService inventoryService;
    private final AttendanceService attendanceService;
    private final EvaluationService evaluationService;
    private final PointsService pointsService;
    private final Path reportsDirectory;
    private final ZoneId zoneId;

    public ReportService(
            UserService userService,
            InventoryService inventoryService,
            AttendanceService attendanceService,
            EvaluationService evaluationService,
            PointsService pointsService,
            Path dataDirectory
    ) {
        this(
                userService,
                inventoryService,
                attendanceService,
                evaluationService,
                pointsService,
                dataDirectory,
                ZoneId.systemDefault()
        );
    }

    public ReportService(
            UserService userService,
            InventoryService inventoryService,
            AttendanceService attendanceService,
            EvaluationService evaluationService,
            PointsService pointsService,
            Path dataDirectory,
            ZoneId zoneId
    ) {
        this.userService = Objects.requireNonNull(userService);
        this.inventoryService = Objects.requireNonNull(inventoryService);
        this.attendanceService = Objects.requireNonNull(attendanceService);
        this.evaluationService = Objects.requireNonNull(evaluationService);
        this.pointsService = Objects.requireNonNull(pointsService);
        this.reportsDirectory = Objects.requireNonNull(dataDirectory)
                .toAbsolutePath()
                .normalize()
                .resolve("reports");
        this.zoneId = Objects.requireNonNull(zoneId);
    }

    public List<List<String>> inventoryReport() {
        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of(
                "Product ID", "Product Name", "Category",
                "Unit Price", "Quantity", "Reorder Level",
                "Low Stock", "Active"
        ));

        inventoryService.getAllProducts().stream()
                .sorted(Comparator.comparing(Product::getId))
                .forEach(product -> rows.add(List.of(
                        product.getId(),
                        product.getName(),
                        product.getCategory(),
                        product.getUnitPrice().toPlainString(),
                        String.valueOf(product.getQuantity()),
                        String.valueOf(product.getReorderLevel()),
                        String.valueOf(product.isActive() && product.isLowStock()),
                        String.valueOf(product.isActive())
                )));

        return immutableRows(rows);
    }

    public List<List<String>> lowStockReport() {
        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of(
                "Product ID", "Product Name", "Category",
                "Current Quantity", "Reorder Level", "Unit Price"
        ));

        inventoryService.getAllProducts().stream()
                .filter(Product::isActive)
                .filter(Product::isLowStock)
                .sorted(Comparator.comparing(Product::getName))
                .forEach(product -> rows.add(List.of(
                        product.getId(),
                        product.getName(),
                        product.getCategory(),
                        String.valueOf(product.getQuantity()),
                        String.valueOf(product.getReorderLevel()),
                        product.getUnitPrice().toPlainString()
                )));

        return immutableRows(rows);
    }

    public List<List<String>> stockTransactionReport(
            LocalDate startDate,
            LocalDate endDate
    ) {
        validateDateRange(startDate, endDate);

        Map<String, String> userNames = userNameLookup();
        Map<String, String> productNames = inventoryService.getAllProducts()
                .stream()
                .collect(Collectors.toMap(
                        Product::getId,
                        Product::getName,
                        (first, ignored) -> first
                ));

        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of(
                "Transaction ID", "Date", "Type",
                "Product ID", "Product Name", "Quantity",
                "Performed By", "Reference"
        ));

        inventoryService.getAllTransactions().stream()
                .filter(transaction -> isWithinRange(
                        transaction.getTimestamp(), startDate, endDate))
                .sorted(Comparator.comparing(StockTransaction::getTimestamp))
                .forEach(transaction -> rows.add(List.of(
                        transaction.getTransactionId(),
                        formatTimestamp(transaction.getTimestamp()),
                        transaction.getTransactionType(),
                        transaction.getProductId(),
                        productNames.getOrDefault(
                                transaction.getProductId(), "Unknown Product"),
                        String.valueOf(transaction.getQuantity()),
                        userNames.getOrDefault(
                                transaction.getPerformedByUserId(), "Unknown User"),
                        transaction.getReference()
                )));

        return immutableRows(rows);
    }

    public List<List<String>> employeeReport() {
        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of(
                "Employee ID", "Name", "Email",
                "Role", "Active", "Points Balance"
        ));

        userService.getAllUsers().stream()
                .filter(WarehouseStaff.class::isInstance)
                .sorted(Comparator.comparing(User::getId))
                .forEach(user -> rows.add(List.of(
                        user.getId(),
                        user.getName(),
                        user.getEmail(),
                        user.getRole(),
                        String.valueOf(user.isActive()),
                        String.valueOf(pointsService.getEmployeeBalance(user.getId()))
                )));

        return immutableRows(rows);
    }

    public List<List<String>> attendanceReport(
            LocalDate startDate,
            LocalDate endDate
    ) {
        validateDateRange(startDate, endDate);

        Map<String, String> userNames = userNameLookup();

        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of(
                "Record ID", "Employee ID", "Employee Name",
                "Date", "Status", "Attendance Credit",
                "Recorded By", "Notes"
        ));

        attendanceService.getAllRecords().stream()
                .filter(record -> isWithinRange(
                        record.getAttendanceDate(), startDate, endDate))
                .sorted(Comparator.comparing(AttendanceRecord::getAttendanceDate)
                        .thenComparing(AttendanceRecord::getEmployeeId))
                .forEach(record -> rows.add(List.of(
                        record.getRecordId(),
                        record.getEmployeeId(),
                        userNames.getOrDefault(
                                record.getEmployeeId(), "Unknown Employee"),
                        record.getAttendanceDate().toString(),
                        record.getStatus().name(),
                        String.valueOf(record.getStatus().getAttendanceCredit()),
                        userNames.getOrDefault(
                                record.getRecordedByUserId(), "Unknown User"),
                        record.getNotes()
                )));

        return immutableRows(rows);
    }

    public List<List<String>> evaluationReport(
            LocalDate startDate,
            LocalDate endDate
    ) {
        validateDateRange(startDate, endDate);

        Map<String, String> userNames = userNameLookup();

        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of(
                "Evaluation ID", "Employee ID", "Employee Name",
                "Week Start", "Week End", "Performance Score",
                "Productivity Score", "Attendance Score", "Final Score",
                "Status", "Evaluated By", "Reviewed By",
                "Reviewed At", "Review Comment"
        ));

        evaluationService.getAllEvaluations().stream()
                .filter(evaluation ->
                        !evaluation.getWeekEnd().isBefore(startDate)
                        && !evaluation.getWeekStart().isAfter(endDate))
                .sorted(Comparator.comparing(Evaluation::getWeekStart)
                        .thenComparing(Evaluation::getEmployeeId))
                .forEach(evaluation -> rows.add(List.of(
                        evaluation.getEvaluationId(),
                        evaluation.getEmployeeId(),
                        userNames.getOrDefault(
                                evaluation.getEmployeeId(), "Unknown Employee"),
                        evaluation.getWeekStart().toString(),
                        evaluation.getWeekEnd().toString(),
                        evaluation.getPerformanceScore().toPlainString(),
                        evaluation.getProductivityScore().toPlainString(),
                        evaluation.getAttendanceScore().toPlainString(),
                        evaluation.getFinalScore().toPlainString(),
                        evaluation.getStatus().name(),
                        userNames.getOrDefault(
                                evaluation.getEvaluatedByUserId(), "Unknown User"),
                        optionalUserName(
                                evaluation.getReviewedByUserId(), userNames),
                        formatOptionalTimestamp(evaluation.getReviewedAt()),
                        evaluation.getReviewComment()
                )));

        return immutableRows(rows);
    }

    public List<List<String>> pointsReport(
            LocalDate startDate,
            LocalDate endDate
    ) {
        validateDateRange(startDate, endDate);

        Map<String, String> userNames = userNameLookup();

        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of(
                "Transaction ID", "Date", "Employee ID",
                "Employee Name", "Type", "Points", "Reason",
                "Created By", "Status", "Reviewed By",
                "Reviewed At", "Review Comment"
        ));

        pointsService.getAllTransactions().stream()
                .filter(transaction -> isWithinRange(
                        transaction.getCreatedAt(), startDate, endDate))
                .sorted(Comparator.comparing(PointsTransaction::getCreatedAt))
                .forEach(transaction -> rows.add(List.of(
                        transaction.getTransactionId(),
                        formatTimestamp(transaction.getCreatedAt()),
                        transaction.getEmployeeId(),
                        userNames.getOrDefault(
                                transaction.getEmployeeId(), "Unknown Employee"),
                        transaction.getType(),
                        String.valueOf(transaction.getPoints()),
                        transaction.getReason(),
                        userNames.getOrDefault(
                                transaction.getCreatedByUserId(), "Unknown User"),
                        transaction.getStatus().name(),
                        optionalUserName(
                                transaction.getReviewedByUserId(), userNames),
                        formatOptionalTimestamp(transaction.getReviewedAt()),
                        transaction.getReviewComment()
                )));

        return immutableRows(rows);
    }

    public List<List<String>> employeeAttendanceReport(
            User requester,
            LocalDate startDate,
            LocalDate endDate
    ) {
        String employeeId = requireStaffRequester(requester);
        return filterEmployeeRows(
                attendanceReport(startDate, endDate), 1, employeeId);
    }

    public List<List<String>> employeeEvaluationReport(
            User requester,
            LocalDate startDate,
            LocalDate endDate
    ) {
        String employeeId = requireStaffRequester(requester);
        return filterEmployeeRows(
                evaluationReport(startDate, endDate), 1, employeeId);
    }

    public List<List<String>> employeePointsReport(
            User requester,
            LocalDate startDate,
            LocalDate endDate
    ) {
        String employeeId = requireStaffRequester(requester);
        return filterEmployeeRows(
                pointsReport(startDate, endDate), 2, employeeId);
    }

    private String requireStaffRequester(User requester) {
        if (!(requester instanceof WarehouseStaff)
                || requester.getId() == null
                || requester.getId().isBlank()) {
            throw new IllegalArgumentException(
                    "An employee account is required.");
        }

        User storedUser;

        try {
            storedUser = userService.findById(requester.getId());
        } catch (java.util.NoSuchElementException exception) {
            throw new IllegalArgumentException(
                    "The employee account no longer exists.");
        }

        if (!(storedUser instanceof WarehouseStaff)
                || !storedUser.isActive()) {
            throw new IllegalStateException(
                    "The employee account is inactive or unavailable.");
        }

        return storedUser.getId();
    }

    private List<List<String>> filterEmployeeRows(
            List<List<String>> rows,
            int employeeIdColumn,
            String employeeId
    ) {
        List<List<String>> filtered = new ArrayList<>();
        filtered.add(rows.get(0));

        rows.stream()
                .skip(1)
                .filter(row -> row.get(employeeIdColumn)
                        .equalsIgnoreCase(employeeId))
                .forEach(filtered::add);

        return immutableRows(filtered);
    }

    public Path exportCsv(
            String reportName,
            List<List<String>> rows
    ) throws IOException {
        Objects.requireNonNull(rows, "Report rows cannot be null.");

        String safeName = Objects.requireNonNull(
                reportName, "Report name cannot be null.")
                .trim()
                .toLowerCase()
                .replaceAll("[^a-z0-9_-]", "_");

        if (safeName.isBlank()) {
            throw new IllegalArgumentException(
                    "Report name cannot be empty.");
        }

        Files.createDirectories(reportsDirectory);

        Path target = reportsDirectory.resolve(safeName + ".csv");
        Path temporary = Files.createTempFile(
                reportsDirectory, safeName + "-", ".tmp");

        try {
            StringBuilder content = new StringBuilder();

            for (List<String> row : rows) {
                List<String> safeRow = row.stream()
                        .map(this::sanitizeSpreadsheetCell)
                        .toList();

                content.append(CsvUtils.encodeRow(safeRow))
                        .append(System.lineSeparator());
            }

            Files.writeString(
                    temporary,
                    content.toString(),
                    StandardCharsets.UTF_8
            );

            try {
                Files.move(
                        temporary,
                        target,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE
                );
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(
                        temporary,
                        target,
                        StandardCopyOption.REPLACE_EXISTING
                );
            }

            return target;
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private String sanitizeSpreadsheetCell(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }

        int index = 0;

        while (index < value.length()
                && Character.isWhitespace(value.charAt(index))) {
            index++;
        }

        if (index == value.length()) {
            return value;
        }

        char first = value.charAt(index);

        if (first == '=' || first == '+' || first == '-'
                || first == '@' || first == '\t'
                || first == '\r') {
            return "'" + value;
        }

        return value;
    }

    private Map<String, String> userNameLookup() {
        return userService.getAllUsers().stream()
                .collect(Collectors.toMap(
                        User::getId,
                        User::getName,
                        (first, ignored) -> first,
                        HashMap::new
                ));
    }

    private String optionalUserName(
            String userId,
            Map<String, String> userNames
    ) {
        if (userId == null || userId.isBlank()) {
            return "";
        }

        return userNames.getOrDefault(userId, "Unknown User");
    }

    private boolean isWithinRange(
            LocalDate date,
            LocalDate startDate,
            LocalDate endDate
    ) {
        return !date.isBefore(startDate) && !date.isAfter(endDate);
    }

    private boolean isWithinRange(
            Instant timestamp,
            LocalDate startDate,
            LocalDate endDate
    ) {
        LocalDate date = timestamp.atZone(zoneId).toLocalDate();
        return isWithinRange(date, startDate, endDate);
    }

    private String formatTimestamp(Instant timestamp) {
        return TIMESTAMP_FORMAT.format(timestamp.atZone(zoneId));
    }

    private String formatOptionalTimestamp(Instant timestamp) {
        return timestamp == null ? "" : formatTimestamp(timestamp);
    }

    private void validateDateRange(
            LocalDate startDate,
            LocalDate endDate
    ) {
        Objects.requireNonNull(startDate, "Start date cannot be null.");
        Objects.requireNonNull(endDate, "End date cannot be null.");

        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException(
                    "Start date cannot be after end date.");
        }
    }

    private List<List<String>> immutableRows(List<List<String>> rows) {
        return rows.stream()
                .map(List::copyOf)
                .toList();
    }
}
