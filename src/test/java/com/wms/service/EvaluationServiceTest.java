package com.wms.service;

import com.wms.model.attendance.AttendanceStatus;
import com.wms.model.evaluation.Evaluation;
import com.wms.model.evaluation.EvaluationStatus;
import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;
import com.wms.concurrent.ApplicationLock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EvaluationServiceTest {

    private AttendanceService attendanceService;
    private EvaluationService evaluationService;

    private final LocalDate monday = LocalDate.of(2026, 12, 21);

    private final User employee = new WarehouseStaff(
            "STF001",
            "Test Employee",
            "employee@wms.local");

    private final User manager = new WarehouseManager(
            "MGR001",
            "Test Manager",
            "manager@wms.local");

    private final User admin = new Admin(
            "ADM001",
            "Test Admin",
            "admin@wms.local");

    @BeforeEach
    void setUp() {
        attendanceService = new AttendanceService();
        evaluationService = new EvaluationService(attendanceService);

        // Five present days and one late day.
        for (int day = 0; day < 5; day++) {
            attendanceService.recordAttendance(
                    "STF001",
                    monday.plusDays(day),
                    AttendanceStatus.PRESENT,
                    "MGR001",
                    "");
        }

        attendanceService.recordAttendance(
                "STF001",
                monday.plusDays(5),
                AttendanceStatus.LATE,
                "MGR001",
                "");
    }

    private Evaluation createEvaluation() {
        return evaluationService.createEvaluation(
                employee,
                monday,
                new BigDecimal("85"),
                new BigDecimal("90"),
                manager);
    }

    @Test
    void shouldRejectDifferentApplicationLock() {
        ApplicationLock differentLock = new ApplicationLock();

        assertThrows(
                IllegalArgumentException.class,
                () -> new EvaluationService(attendanceService, differentLock));
    }

    @Test
    void shouldCreateWeeklyEvaluation() {
        Evaluation evaluation = createEvaluation();

        assertNotNull(evaluation.getEvaluationId());
        assertEquals("STF001", evaluation.getEmployeeId());
        assertEquals(monday, evaluation.getWeekStart());
        assertEquals(monday.plusDays(6), evaluation.getWeekEnd());
        assertEquals(
                EvaluationStatus.PENDING_REVIEW,
                evaluation.getStatus());
    }

    @Test
    void shouldCalculateWeightedFinalScore() {
        Evaluation evaluation = createEvaluation();

        // Attendance = (100 * 5 + 50) / 6 = 91.67
        // Final = (85 * .40) + (90 * .35) + (91.67 * .25)
        // = 88.92
        assertEquals(
                new BigDecimal("91.67"),
                evaluation.getAttendanceScore());

        assertEquals(
                new BigDecimal("88.42"),
                evaluation.getFinalScore());
    }

    @Test
    void shouldRejectDuplicateWeeklyEvaluation() {
        createEvaluation();

        assertThrows(
                IllegalArgumentException.class,
                this::createEvaluation);

        assertEquals(1, evaluationService.getEvaluationCount());
    }

    @Test
    void shouldRejectNonMondayWeekStart() {
        assertThrows(
                IllegalArgumentException.class,
                () -> evaluationService.createEvaluation(
                        employee,
                        monday.plusDays(1),
                        new BigDecimal("80"),
                        new BigDecimal("80"),
                        manager));
    }

    @Test
    void shouldRejectInvalidPerformanceScore() {
        assertThrows(
                IllegalArgumentException.class,
                () -> evaluationService.createEvaluation(
                        employee,
                        monday,
                        new BigDecimal("101"),
                        new BigDecimal("80"),
                        manager));
    }

    @Test
    void shouldRejectAdminAsEvaluator() {
        assertThrows(
                IllegalArgumentException.class,
                () -> evaluationService.createEvaluation(
                        employee,
                        monday,
                        new BigDecimal("80"),
                        new BigDecimal("80"),
                        admin));
    }

    @Test
    void shouldRejectInactiveManager() {
        manager.setActive(false);

        assertThrows(
                IllegalArgumentException.class,
                this::createEvaluation);
    }

    @Test
    void shouldApprovePendingEvaluation() {
        Evaluation created = createEvaluation();

        Evaluation approved = evaluationService.approveEvaluation(
                created.getEvaluationId(),
                manager,
                "Reviewed and approved");

        assertEquals(
                EvaluationStatus.APPROVED,
                approved.getStatus());

        assertEquals("MGR001", approved.getReviewedByUserId());
        assertNotNull(approved.getReviewedAt());

        assertEquals(
                EvaluationStatus.APPROVED,
                evaluationService.findById(
                        created.getEvaluationId()).getStatus());
    }

    @Test
    void shouldRejectEvaluationWithReason() {
        Evaluation created = createEvaluation();

        Evaluation rejected = evaluationService.rejectEvaluation(
                created.getEvaluationId(),
                manager,
                "Insufficient performance evidence");

        assertEquals(
                EvaluationStatus.REJECTED,
                rejected.getStatus());

        assertEquals(
                "Insufficient performance evidence",
                rejected.getReviewComment());
    }

    @Test
    void shouldRejectBlankRejectionReason() {
        Evaluation created = createEvaluation();

        assertThrows(
                IllegalArgumentException.class,
                () -> evaluationService.rejectEvaluation(
                        created.getEvaluationId(),
                        manager,
                        " "));
    }

    @Test
    void shouldNotAllowReviewingEvaluationTwice() {
        Evaluation created = createEvaluation();

        evaluationService.approveEvaluation(
                created.getEvaluationId(),
                manager,
                "Approved");

        assertThrows(
                IllegalStateException.class,
                () -> evaluationService.approveEvaluation(
                        created.getEvaluationId(),
                        manager,
                        "Second approval"));
    }

    @Test
    void shouldRejectEvaluationWithoutAttendanceRecords() {
        User anotherEmployee = new WarehouseStaff(
                "STF002",
                "Another Employee",
                "another@wms.local");

        assertThrows(
                IllegalStateException.class,
                () -> evaluationService.createEvaluation(
                        anotherEmployee,
                        monday,
                        new BigDecimal("80"),
                        new BigDecimal("80"),
                        manager));
    }

    private Evaluation buildEvaluation(
            String id,
            String employeeId,
            LocalDate weekStart) {
        return new Evaluation(
                id,
                employeeId,
                weekStart,
                weekStart.plusDays(6),
                new BigDecimal("85"),
                new BigDecimal("90"),
                new BigDecimal("95"),
                new BigDecimal("89.75"),
                "MGR001",
                Instant.parse("2026-12-28T00:00:00Z"),
                EvaluationStatus.PENDING_REVIEW,
                null,
                null,
                "");
    }

    @Test
    void shouldRestoreEvaluationsAndRebuildIndexes() {
        EvaluationService service = new EvaluationService(attendanceService);

        Evaluation first = buildEvaluation(
                "EVAL001", "STF001", monday);

        Evaluation second = buildEvaluation(
                "EVAL002", "STF002", monday.plusWeeks(1));

        service.restoreEvaluations(List.of(first, second));

        assertEquals(2, service.getEvaluationCount());
        assertEquals(2, service.getAllEvaluations().size());

        assertEquals(
                "EVAL001",
                service.findByEmployeeAndWeek("STF001", monday)
                        .getEvaluationId());

        assertEquals(
                "EVAL002",
                service.findByEmployeeAndWeek("STF002", monday.plusWeeks(1))
                        .getEvaluationId());
    }

    @Test
    void shouldPreserveReviewedEvaluationDuringRestoration() {
        EvaluationService service = new EvaluationService(attendanceService);

        Evaluation approved = buildEvaluation(
                "EVAL001", "STF001", monday).withReview(
                        EvaluationStatus.APPROVED,
                        "MGR001",
                        "Performance verified",
                        Instant.parse("2026-12-28T01:00:00Z"));

        service.restoreEvaluations(List.of(approved));

        Evaluation restored = service.findById("EVAL001");

        assertEquals(EvaluationStatus.APPROVED, restored.getStatus());
        assertEquals("MGR001", restored.getReviewedByUserId());
        assertEquals(
                Instant.parse("2026-12-28T01:00:00Z"),
                restored.getReviewedAt());
        assertEquals("Performance verified", restored.getReviewComment());
    }

    @Test
    void shouldRejectDuplicateEvaluationIdsDuringRestoration() {
        EvaluationService service = new EvaluationService(attendanceService);

        Evaluation first = buildEvaluation(
                "EVAL001", "STF001", monday);

        Evaluation duplicate = buildEvaluation(
                "EVAL001", "STF002", monday);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.restoreEvaluations(
                        List.of(first, duplicate)));

        assertEquals(0, service.getEvaluationCount());
    }

    @Test
    void shouldRejectDuplicateEmployeeWeekDuringRestoration() {
        EvaluationService service = new EvaluationService(attendanceService);

        Evaluation first = buildEvaluation(
                "EVAL001", "STF001", monday);

        Evaluation duplicate = buildEvaluation(
                "EVAL002", "STF001", monday);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.restoreEvaluations(
                        List.of(first, duplicate)));

        assertEquals(0, service.getEvaluationCount());
    }

    @Test
    void shouldRejectNonMondayEvaluationDuringRestoration() {
        EvaluationService service = new EvaluationService(attendanceService);

        Evaluation invalid = buildEvaluation(
                "EVAL001", "STF001", monday.plusDays(1));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.restoreEvaluations(List.of(invalid)));

        assertEquals(0, service.getEvaluationCount());
    }

    @Test
    void shouldRejectInvalidSevenDayPeriodDuringRestoration() {
        EvaluationService service = new EvaluationService(attendanceService);

        Evaluation invalid = new Evaluation(
                "EVAL001",
                "STF001",
                monday,
                monday.plusDays(5),
                new BigDecimal("85"),
                new BigDecimal("90"),
                new BigDecimal("95"),
                new BigDecimal("89.75"),
                "MGR001",
                Instant.parse("2026-12-28T00:00:00Z"),
                EvaluationStatus.PENDING_REVIEW,
                null,
                null,
                "");

        assertThrows(
                IllegalArgumentException.class,
                () -> service.restoreEvaluations(List.of(invalid)));

        assertEquals(0, service.getEvaluationCount());
    }

    @Test
    void shouldRejectNullEvaluationDuringRestoration() {
        EvaluationService service = new EvaluationService(attendanceService);

        assertThrows(
                NullPointerException.class,
                () -> service.restoreEvaluations(
                        Arrays.asList(
                                buildEvaluation(
                                        "EVAL001", "STF001", monday),
                                null)));

        assertEquals(0, service.getEvaluationCount());
    }

    @Test
    void shouldRejectRestorationIntoNonEmptyEvaluationService() {
        EvaluationService service = new EvaluationService(attendanceService);

        Evaluation existing = buildEvaluation(
                "EVAL001", "STF001", monday);

        service.restoreEvaluations(List.of(existing));

        assertThrows(
                IllegalStateException.class,
                () -> service.restoreEvaluations(List.of()));

        assertEquals(1, service.getEvaluationCount());
    }

    @Test
    void shouldRejectPendingEvaluationWithReviewMetadata() {
        EvaluationService service = new EvaluationService(attendanceService);

        Evaluation invalid = new Evaluation(
                "EVAL001",
                "STF001",
                monday,
                monday.plusDays(6),
                new BigDecimal("85"),
                new BigDecimal("90"),
                new BigDecimal("95"),
                new BigDecimal("89.75"),
                "MGR001",
                Instant.parse("2026-12-28T00:00:00Z"),
                EvaluationStatus.PENDING_REVIEW,
                "MGR001",
                Instant.parse("2026-12-28T01:00:00Z"),
                "Unexpected review");

        assertThrows(
                IllegalArgumentException.class,
                () -> service.restoreEvaluations(List.of(invalid)));

        assertEquals(0, service.getEvaluationCount());
    }
}