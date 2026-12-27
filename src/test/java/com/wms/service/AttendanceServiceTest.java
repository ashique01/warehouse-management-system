
package com.wms.service;

import com.wms.model.attendance.AttendanceRecord;
import com.wms.model.attendance.AttendanceStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AttendanceServiceTest {

    private AttendanceService attendanceService;

    private final LocalDate monday = LocalDate.of(2026, 12, 21);

    @BeforeEach
    void setUp() {
        attendanceService = new AttendanceService();
    }

    private AttendanceRecord record(
            int day,
            AttendanceStatus status) {
        return attendanceService.recordAttendance(
                "U001",
                monday.plusDays(day),
                status,
                "MANAGER001",
                "Test attendance");
    }

    @Test
    void shouldRecordAttendance() {
        AttendanceRecord record = record(0, AttendanceStatus.PRESENT);

        assertNotNull(record.getRecordId());
        assertEquals("U001", record.getEmployeeId());
        assertEquals(AttendanceStatus.PRESENT, record.getStatus());
        assertEquals("MANAGER001", record.getRecordedByUserId());
    }

    @Test
    void shouldRejectDuplicateEmployeeDateRecord() {
        record(0, AttendanceStatus.PRESENT);

        assertThrows(
                IllegalArgumentException.class,
                () -> record(0, AttendanceStatus.ABSENT));

        assertEquals(1, attendanceService.getRecordCount());
    }

    @Test
    void shouldFindAttendanceByEmployeeAndDate() {
        record(0, AttendanceStatus.PRESENT);

        AttendanceRecord found = attendanceService.findAttendance(
                "U001", monday);

        assertNotNull(found);
        assertEquals(AttendanceStatus.PRESENT, found.getStatus());
    }

    @Test
    void shouldReturnNullForMissingAttendance() {
        assertNull(attendanceService.findAttendance("U001", monday));
    }

    @Test
    void shouldUpdateAttendanceRecord() {
        record(0, AttendanceStatus.LATE);

        AttendanceRecord updated = attendanceService.updateAttendance(
                "U001",
                monday,
                AttendanceStatus.PRESENT,
                "MANAGER002",
                "Corrected attendance");

        assertEquals(AttendanceStatus.PRESENT, updated.getStatus());
        assertEquals("MANAGER002", updated.getRecordedByUserId());
        assertEquals(1, attendanceService.getRecordCount());
    }

    @Test
    void shouldRejectUpdatingMissingAttendance() {
        assertThrows(
                IllegalArgumentException.class,
                () -> attendanceService.updateAttendance(
                        "U001",
                        monday,
                        AttendanceStatus.PRESENT,
                        "MANAGER001",
                        ""));
    }

    @Test
    void shouldCalculateAttendanceScoreWithLateCredit() {
        record(0, AttendanceStatus.PRESENT);
        record(1, AttendanceStatus.PRESENT);
        record(2, AttendanceStatus.PRESENT);
        record(3, AttendanceStatus.PRESENT);
        record(4, AttendanceStatus.LATE);
        record(5, AttendanceStatus.ABSENT);

        double score = attendanceService.calculateAttendanceScore(
                "U001", monday, monday.plusDays(6));

        assertEquals(75.0, score, 0.001);
    }

    @Test
    void shouldExcludeApprovedLeaveFromCalculation() {
        record(0, AttendanceStatus.PRESENT);
        record(1, AttendanceStatus.PRESENT);
        record(2, AttendanceStatus.APPROVED_LEAVE);

        double score = attendanceService.calculateAttendanceScore(
                "U001", monday, monday.plusDays(6));

        assertEquals(100.0, score, 0.001);
    }

    @Test
    void shouldReturnZeroWhenAllEligibleDaysAreAbsent() {
        record(0, AttendanceStatus.ABSENT);
        record(1, AttendanceStatus.ABSENT);

        double score = attendanceService.calculateAttendanceScore(
                "U001", monday, monday.plusDays(6));

        assertEquals(0.0, score, 0.001);
    }

    @Test
    void shouldRejectScoreCalculationWithOnlyApprovedLeave() {
        record(0, AttendanceStatus.APPROVED_LEAVE);

        assertThrows(
                IllegalStateException.class,
                () -> attendanceService.calculateAttendanceScore(
                        "U001", monday, monday.plusDays(6)));
    }

    @Test
    void shouldFilterRecordsByDateRange() {
        record(0, AttendanceStatus.PRESENT);
        record(1, AttendanceStatus.LATE);
        record(2, AttendanceStatus.ABSENT);

        List<AttendanceRecord> results = attendanceService.getEmployeeRecords(
                "U001",
                monday,
                monday.plusDays(1));

        assertEquals(2, results.size());
    }

    @Test
    void shouldReturnImmutableRecordList() {
        record(0, AttendanceStatus.PRESENT);

        List<AttendanceRecord> records = attendanceService.getAllRecords();

        assertThrows(
                UnsupportedOperationException.class,
                records::clear);
    }

    @Test
    void shouldRejectInvalidDateRange() {
        assertThrows(
                IllegalArgumentException.class,
                () -> attendanceService.getEmployeeRecords(
                        "U001",
                        monday.plusDays(2),
                        monday));
    }

    @Test
    void shouldRestoreAttendanceRecords() {
        AttendanceService service = new AttendanceService();

        AttendanceRecord present = new AttendanceRecord(
                "ATT001",
                "EMP001",
                LocalDate.of(2026, 12, 21),
                AttendanceStatus.PRESENT,
                "MGR001",
                "On time");

        AttendanceRecord late = new AttendanceRecord(
                "ATT002",
                "EMP002",
                LocalDate.of(2026, 12, 21),
                AttendanceStatus.LATE,
                "MGR001",
                "Late arrival");

        service.restoreAttendance(List.of(present, late));

        assertEquals(2, service.getAllRecords().size());
        assertTrue(service.getAllRecords().stream()
                .anyMatch(record -> record.getRecordId().equals("ATT001")));

        assertTrue(service.getAllRecords().stream()
                .anyMatch(record -> record.getRecordId().equals("ATT002")));
    }

    @Test
    void shouldRejectDuplicateAttendanceRecordIds() {
        AttendanceService service = new AttendanceService();

        AttendanceRecord first = new AttendanceRecord(
                "ATT001", "EMP001",
                LocalDate.of(2026, 12, 21),
                AttendanceStatus.PRESENT, "MGR001", "");

        AttendanceRecord duplicate = new AttendanceRecord(
                "ATT001", "EMP002",
                LocalDate.of(2026, 12, 21),
                AttendanceStatus.LATE, "MGR001", "");

        assertThrows(
                IllegalArgumentException.class,
                () -> service.restoreAttendance(List.of(first, duplicate)));

        assertTrue(service.getAllRecords().isEmpty());
    }

    @Test
    void shouldRejectDuplicateEmployeeAttendanceOnSameDate() {
        AttendanceService service = new AttendanceService();

        AttendanceRecord first = new AttendanceRecord(
                "ATT001", "EMP001",
                LocalDate.of(2026, 12, 21),
                AttendanceStatus.PRESENT, "MGR001", "");

        AttendanceRecord duplicate = new AttendanceRecord(
                "ATT002", "EMP001",
                LocalDate.of(2026, 12, 21),
                AttendanceStatus.LATE, "MGR001", "");

        assertThrows(
                IllegalArgumentException.class,
                () -> service.restoreAttendance(List.of(first, duplicate)));

        assertTrue(service.getAllRecords().isEmpty());
    }

    @Test
    void shouldRejectNullAttendanceRecord() {
        AttendanceService service = new AttendanceService();

        assertThrows(
                NullPointerException.class,
                () -> service.restoreAttendance(
                        java.util.Arrays.asList(
                                new AttendanceRecord(
                                        "ATT001", "EMP001",
                                        LocalDate.of(2026, 12, 21),
                                        AttendanceStatus.PRESENT,
                                        "MGR001", ""),
                                null)));

        assertTrue(service.getAllRecords().isEmpty());
    }

    @Test
    void shouldRejectRestorationIntoNonEmptyService() {
        AttendanceService service = new AttendanceService();

        AttendanceRecord existing = new AttendanceRecord(
                "ATT001", "EMP001",
                LocalDate.of(2026, 12, 21),
                AttendanceStatus.PRESENT, "MGR001", "");

        service.restoreAttendance(List.of(existing));

        assertThrows(
                IllegalStateException.class,
                () -> service.restoreAttendance(List.of()));

        assertEquals(1, service.getAllRecords().size());
    }
}
