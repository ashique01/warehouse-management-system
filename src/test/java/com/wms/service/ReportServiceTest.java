package com.wms.service;

import com.wms.ApplicationContext;
import com.wms.model.attendance.AttendanceStatus;
import com.wms.model.evaluation.Evaluation;
import com.wms.model.inventory.Product;
import com.wms.model.points.Reward;
import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;
import com.wms.persistence.CsvUtils;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReportServiceTest {

    @TempDir
    Path tempDir;

    private ApplicationContext context;
    private ReportService reportService;

    private final LocalDate monday = LocalDate.of(2026, 12, 21);

    private final User employee = new WarehouseStaff(
            "STF001",
            "Test Employee",
            "employee@wms.local");

    private final User secondEmployee = new WarehouseStaff(
            "STF002",
            "Second Employee",
            "second@wms.local");

    private final User manager = new WarehouseManager(
            "MGR001",
            "Test Manager",
            "manager@wms.local");

    @BeforeEach
    void setUp() throws IOException {
        context = new ApplicationContext(tempDir);

        context.getUserService().addUser(
                new Admin("ADM001", "Test Admin", "admin@wms.local"));
        context.getUserService().addUser(manager);
        context.getUserService().addUser(employee);
        context.getUserService().addUser(secondEmployee);

        reportService = new ReportService(
                context.getUserService(),
                context.getInventoryService(),
                context.getAttendanceService(),
                context.getEvaluationService(),
                context.getPointsService(),
                tempDir,
                ZoneOffset.UTC);
    }

    private void recordAttendance(
            String employeeId,
            LocalDate date,
            AttendanceStatus status
    ) {
        context.getAttendanceService().recordAttendance(
                employeeId,
                date,
                status,
                manager.getId(),
                "Test attendance");
    }

    private Evaluation createEvaluation() {
        for (int day = 0; day < 5; day++) {
            recordAttendance(
                    employee.getId(),
                    monday.plusDays(day),
                    AttendanceStatus.PRESENT);
        }

        return context.getEvaluationService().createEvaluation(
                employee,
                monday,
                new BigDecimal("85"),
                new BigDecimal("90"),
                manager);
    }

    private Reward createReward() {
        return context.getPointsService().createReward(
                employee.getId(),
                20,
                "Excellent performance",
                manager.getId());
    }

    @Test
    void shouldGenerateInventoryReport() {
        context.getInventoryService().addProduct(new Product(
                "PRD002",
                "Safety Boots",
                "Safety",
                new BigDecimal("75.50"),
                12,
                5));

        List<List<String>> report = reportService.inventoryReport();

        assertEquals(
                List.of(
                        "Product ID", "Product Name", "Category",
                        "Unit Price", "Quantity", "Reorder Level",
                        "Low Stock", "Active"),
                report.get(0));

        assertEquals(
                List.of(
                        "PRD002", "Safety Boots", "Safety",
                        "75.50", "12", "5", "false", "true"),
                report.get(1));
    }

    @Test
    void shouldGenerateLowStockReport() {
        context.getInventoryService().addProduct(new Product(
                "PRD001",
                "Safety Gloves",
                "Safety",
                new BigDecimal("12.50"),
                3,
                5));

        context.getInventoryService().addProduct(new Product(
                "PRD002",
                "Safety Boots",
                "Safety",
                new BigDecimal("75.50"),
                20,
                5));

        List<List<String>> report = reportService.lowStockReport();

        assertEquals(2, report.size());
        assertEquals("PRD001", report.get(1).get(0));
        assertEquals("Safety Gloves", report.get(1).get(1));
        assertEquals("3", report.get(1).get(3));
    }

    @Test
    void shouldGenerateEmployeeReportWithPointsBalance() {
        Reward reward = createReward();

        context.getPointsService().approveTransaction(
                reward.getTransactionId(),
                manager.getId(),
                "Approved");

        List<List<String>> report = reportService.employeeReport();

        assertEquals(3, report.size());
        assertEquals(
                List.of(
                        "Employee ID", "Name", "Email",
                        "Role", "Active", "Points Balance"),
                report.get(0));

        List<String> employeeRow = report.stream()
                .filter(row -> row.get(0).equals("STF001"))
                .findFirst()
                .orElseThrow();

        assertEquals("Test Employee", employeeRow.get(1));
        assertEquals("STAFF", employeeRow.get(3));
        assertEquals("true", employeeRow.get(4));
        assertEquals("20", employeeRow.get(5));
    }

    @Test
    void shouldGenerateAttendanceReportWithinInclusiveDateRange() {
        recordAttendance(
                employee.getId(), monday, AttendanceStatus.PRESENT);
        recordAttendance(
                employee.getId(), monday.plusDays(1), AttendanceStatus.LATE);
        recordAttendance(
                secondEmployee.getId(), monday.plusDays(1), AttendanceStatus.ABSENT);
        recordAttendance(
                employee.getId(), monday.plusDays(2), AttendanceStatus.PRESENT);

        List<List<String>> report = reportService.attendanceReport(
                monday,
                monday.plusDays(1));

        assertEquals(4, report.size());
        assertEquals("STF001", report.get(1).get(1));
        assertEquals("PRESENT", report.get(1).get(4));
        assertEquals("100", report.get(1).get(5));
        assertEquals("STF001", report.get(2).get(1));
        assertEquals("LATE", report.get(2).get(4));
        assertEquals("50", report.get(2).get(5));
        assertEquals("STF002", report.get(3).get(1));
    }

    @Test
    void shouldIncludeEvaluationWhenItsWeekOverlapsDateRange() {
        Evaluation evaluation = createEvaluation();

        // The requested range starts after the evaluation's Monday,
        // but still overlaps its Monday-to-Sunday evaluation week.
        List<List<String>> report = reportService.evaluationReport(
                monday.plusDays(3),
                monday.plusDays(3));

        assertEquals(2, report.size());
        assertEquals(evaluation.getEvaluationId(), report.get(1).get(0));
        assertEquals("STF001", report.get(1).get(1));
        assertEquals("PENDING_REVIEW", report.get(1).get(9));
    }

    @Test
    void shouldGeneratePointsReportForCreationDateRange() {
        Reward reward = createReward();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        List<List<String>> report = reportService.pointsReport(today, today);

        assertEquals(2, report.size());
        assertEquals(reward.getTransactionId(), report.get(1).get(0));
        assertEquals("STF001", report.get(1).get(2));
        assertEquals("REWARD", report.get(1).get(4));
        assertEquals("20", report.get(1).get(5));
        assertEquals("PENDING_APPROVAL", report.get(1).get(8));
    }

    @Test
    void shouldRestrictEmployeeAttendanceReportToRequester() {
        recordAttendance(
                employee.getId(), monday, AttendanceStatus.PRESENT);
        recordAttendance(
                secondEmployee.getId(), monday, AttendanceStatus.ABSENT);

        List<List<String>> report =
                reportService.employeeAttendanceReport(
                        employee,
                        monday,
                        monday.plusDays(1));

        assertEquals(2, report.size());
        assertEquals("STF001", report.get(1).get(1));
        assertTrue(report.stream()
                .skip(1)
                .allMatch(row -> row.get(1).equals("STF001")));
    }

    @Test
    void shouldRestrictEmployeeEvaluationReportToRequester() {
        Evaluation evaluation = createEvaluation();

        List<List<String>> report =
                reportService.employeeEvaluationReport(
                        employee,
                        monday,
                        monday.plusDays(6));

        assertEquals(2, report.size());
        assertEquals(evaluation.getEvaluationId(), report.get(1).get(0));
        assertEquals("STF001", report.get(1).get(1));
    }

    @Test
    void shouldRestrictEmployeePointsReportToRequester() {
        Reward reward = createReward();

        List<List<String>> report =
                reportService.employeePointsReport(
                        employee,
                        LocalDate.now(ZoneOffset.UTC),
                        LocalDate.now(ZoneOffset.UTC));

        assertEquals(2, report.size());
        assertEquals(reward.getTransactionId(), report.get(1).get(0));
        assertEquals("STF001", report.get(1).get(2));
    }

    @Test
    void shouldRejectNonStaffRequester() {
        assertThrows(
                IllegalArgumentException.class,
                () -> reportService.employeeAttendanceReport(
                        manager, monday, monday.plusDays(6)));

        assertThrows(
                IllegalArgumentException.class,
                () -> reportService.employeeEvaluationReport(
                        manager, monday, monday.plusDays(6)));

        assertThrows(
                IllegalArgumentException.class,
                () -> reportService.employeePointsReport(
                        manager, monday, monday.plusDays(6)));
    }

    @Test
    void shouldRejectInactiveStaffRequester() {
        context.getUserService().updateUserStatus("STF001", false);

        assertThrows(
                IllegalStateException.class,
                () -> reportService.employeeAttendanceReport(
                        employee, monday, monday.plusDays(6)));
    }

    @Test
    void shouldRejectInvalidDateRange() {
        assertThrows(
                IllegalArgumentException.class,
                () -> reportService.attendanceReport(
                        monday.plusDays(1), monday));

        assertThrows(
                IllegalArgumentException.class,
                () -> reportService.evaluationReport(
                        monday.plusDays(1), monday));

        assertThrows(
                IllegalArgumentException.class,
                () -> reportService.pointsReport(
                        monday.plusDays(1), monday));
    }

    @Test
    void shouldReturnImmutableReportRows() {
        List<List<String>> report = reportService.inventoryReport();

        assertThrows(
                UnsupportedOperationException.class,
                () -> report.add(List.of("extra")));

        assertThrows(
                UnsupportedOperationException.class,
                () -> report.get(0).add("extra"));
    }

    @Test
    void shouldExportCsvWithEscapedFields() throws IOException {
        List<List<String>> rows = List.of(
                List.of("ID", "Name", "Notes"),
                List.of("1", "Safety, Gloves", "Product \"A\""));

        Path exported = reportService.exportCsv("Inventory Report", rows);

        assertTrue(Files.exists(exported));
        assertEquals("inventory_report.csv", exported.getFileName().toString());
        assertEquals(
                List.of(
                        List.of("ID", "Name", "Notes"),
                        List.of("1", "Safety, Gloves", "Product \"A\"")),
                CsvUtils.parse(Files.readString(exported)));
    }

    @Test
    void shouldProtectCsvExportFromSpreadsheetFormulaInjection()
            throws IOException {
        List<List<String>> rows = List.of(
                List.of("Name", "Value"),
                List.of("Normal", "=SUM(1,2)"),
                List.of("Leading space", "  @SUM(1,2)"),
                List.of("Negative formula", "-1+2"));

        Path exported = reportService.exportCsv("formula_test", rows);

        List<List<String>> parsed = CsvUtils.parse(
                Files.readString(exported));

        assertEquals("'=SUM(1,2)", parsed.get(1).get(1));
        assertEquals("'  @SUM(1,2)", parsed.get(2).get(1));
        assertEquals("'-1+2", parsed.get(3).get(1));
    }

    @Test
    void shouldSanitizeExportFilename() throws IOException {
        Path exported = reportService.exportCsv(
                "  Monthly Report / December 2026  ",
                List.of(List.of("Header")));

        assertEquals(
                "monthly_report___december_2026.csv",
                exported.getFileName().toString());
        assertTrue(Files.exists(exported));
    }

    @Test
    void shouldRejectBlankExportFilename() {
        assertThrows(
                IllegalArgumentException.class,
                () -> reportService.exportCsv(
                        "   ", List.of(List.of("Header"))));
    }
}
