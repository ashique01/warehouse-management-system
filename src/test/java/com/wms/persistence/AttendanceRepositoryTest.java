
package com.wms.persistence;

import com.wms.model.attendance.AttendanceRecord;
import com.wms.model.attendance.AttendanceStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AttendanceRepositoryTest {

    @TempDir
    Path tempDir;

    private FileManager fileManager;
    private AttendanceRepository repository;

    private static final List<String> HEADER = List.of(
            "record_id",
            "employee_id",
            "attendance_date",
            "status",
            "recorded_by_user_id",
            "notes"
    );

    @BeforeEach
    void setUp() {
        fileManager = new FileManager(tempDir);
        repository = new AttendanceRepository(fileManager);
    }

    @Test
    void shouldSaveAndLoadAllAttendanceStatuses() throws IOException {
        List<AttendanceRecord> original = List.of(
                record("A001", "EMP001", "2026-12-21",
                        AttendanceStatus.PRESENT, "MGR001", ""),
                record("A002", "EMP002", "2026-12-21",
                        AttendanceStatus.LATE, "MGR001", "Arrived late"),
                record("A003", "EMP003", "2026-12-21",
                        AttendanceStatus.ABSENT, "MGR001", "No show"),
                record("A004", "EMP004", "2026-12-21",
                        AttendanceStatus.APPROVED_LEAVE,
                        "MGR001", "Approved annual leave")
        );

        repository.saveAll(original);

        List<AttendanceRecord> loaded = repository.findAll();

        assertEquals(4, loaded.size());

        for (int i = 0; i < original.size(); i++) {
            assertRecordEquals(original.get(i), loaded.get(i));
        }
    }

    @Test
    void shouldPreserveAllAttendanceProperties() throws IOException {
        AttendanceRecord original = record(
                "ATT100",
                "EMP100",
                "2026-12-22",
                AttendanceStatus.LATE,
                "MGR100",
                "Train delay"
        );

        repository.saveAll(List.of(original));

        AttendanceRecord loaded = repository.findAll().get(0);

        assertRecordEquals(original, loaded);
    }

    @Test
    void shouldHandleCommasQuotesAndMultilineNotes()
            throws IOException {

        String notes = """
                Employee said, "The train was delayed."
                Manager reviewed the explanation.
                Follow-up required.
                """.trim();

        AttendanceRecord original = record(
                "ATT101",
                "EMP101",
                "2026-12-22",
                AttendanceStatus.LATE,
                "MGR101",
                notes
        );

        repository.saveAll(List.of(original));

        AttendanceRecord loaded = repository.findAll().get(0);

        assertEquals(notes, loaded.getNotes());
    }

    @Test
    void shouldPreserveDifferentDatesForSameEmployee()
            throws IOException {

        List<AttendanceRecord> original = List.of(
                record("ATT201", "EMP201", "2026-12-21",
                        AttendanceStatus.PRESENT, "MGR001", ""),
                record("ATT202", "EMP201", "2026-12-22",
                        AttendanceStatus.LATE, "MGR001", "")
        );

        repository.saveAll(original);

        assertEquals(2, repository.findAll().size());
    }

    @Test
    void shouldReturnEmptyListWhenFileDoesNotExist()
            throws IOException {

        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    void shouldSaveEmptyListAsHeaderOnlyFile() throws IOException {
        repository.saveAll(List.of());

        assertEquals(List.of(HEADER), fileManager.readCsv("attendance.csv"));
        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    void shouldRejectNullAttendanceList() {
        assertThrows(
                NullPointerException.class,
                () -> repository.saveAll(null)
        );
    }

    @Test
    void shouldRejectNullAttendanceRecord() {
        assertThrows(
                NullPointerException.class,
                () -> repository.saveAll(
                        java.util.Arrays.asList(
                                record("ATT301", "EMP301", "2026-12-21",
                                        AttendanceStatus.PRESENT,
                                        "MGR001", ""),
                                null
                        )
                )
        );
    }

    @Test
    void shouldRejectDuplicateRecordIdsBeforeWriting()
            throws IOException {

        repository.saveAll(List.of(
                record("ATT401", "EMP401", "2026-12-21",
                        AttendanceStatus.PRESENT, "MGR001", "")
        ));

        List<List<String>> previousData =
                fileManager.readCsv("attendance.csv");

        List<AttendanceRecord> duplicates = List.of(
                record("ATT402", "EMP402", "2026-12-21",
                        AttendanceStatus.PRESENT, "MGR001", ""),
                record("ATT402", "EMP403", "2026-12-21",
                        AttendanceStatus.LATE, "MGR001", "")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.saveAll(duplicates)
        );

        assertEquals(
                previousData,
                fileManager.readCsv("attendance.csv")
        );
    }

    @Test
    void shouldRejectDuplicateEmployeeAndDateBeforeWriting()
            throws IOException {

        repository.saveAll(List.of(
                record("ATT501", "EMP501", "2026-12-21",
                        AttendanceStatus.PRESENT, "MGR001", "")
        ));

        List<List<String>> previousData =
                fileManager.readCsv("attendance.csv");

        List<AttendanceRecord> duplicates = List.of(
                record("ATT502", "EMP502", "2026-12-21",
                        AttendanceStatus.PRESENT, "MGR001", ""),
                record("ATT503", "EMP502", "2026-12-21",
                        AttendanceStatus.LATE, "MGR001", "")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.saveAll(duplicates)
        );

        assertEquals(
                previousData,
                fileManager.readCsv("attendance.csv")
        );
    }

    @Test
    void shouldRejectInvalidHeader() throws IOException {
        fileManager.writeCsv(
                "attendance.csv",
                List.of(
                        List.of("wrong", "header"),
                        List.of("A1", "E1")
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectIncorrectColumnCount() throws IOException {
        fileManager.writeCsv(
                "attendance.csv",
                List.of(
                        HEADER,
                        List.of("ATT601", "EMP601", "2026-12-21")
                )
        );

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );

        assertTrue(exception.getMessage().contains("row 2"));
    }

    @Test
    void shouldRejectInvalidDate() throws IOException {
        fileManager.writeCsv(
                "attendance.csv",
                List.of(
                        HEADER,
                        List.of(
                                "ATT701",
                                "EMP701",
                                "not-a-date",
                                "PRESENT",
                                "MGR001",
                                ""
                        )
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectInvalidAttendanceStatus() throws IOException {
        fileManager.writeCsv(
                "attendance.csv",
                List.of(
                        HEADER,
                        List.of(
                                "ATT801",
                                "EMP801",
                                "2026-12-21",
                                "UNKNOWN",
                                "MGR001",
                                ""
                        )
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectDuplicateRecordIdsWhenLoading()
            throws IOException {

        fileManager.writeCsv(
                "attendance.csv",
                List.of(
                        HEADER,
                        List.of("ATT901", "EMP901", "2026-12-21",
                                "PRESENT", "MGR001", ""),
                        List.of("ATT901", "EMP902", "2026-12-21",
                                "LATE", "MGR001", "")
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectDuplicateEmployeeDateWhenLoading()
            throws IOException {

        fileManager.writeCsv(
                "attendance.csv",
                List.of(
                        HEADER,
                        List.of("ATT1001", "EMP1001", "2026-12-21",
                                "PRESENT", "MGR001", ""),
                        List.of("ATT1002", "EMP1001", "2026-12-21",
                                "LATE", "MGR001", "")
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectInvalidRecordWithEmptyEmployeeId()
            throws IOException {

        fileManager.writeCsv(
                "attendance.csv",
                List.of(
                        HEADER,
                        List.of("ATT1101", "", "2026-12-21",
                                "PRESENT", "MGR001", "")
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    private AttendanceRecord record(
            String recordId,
            String employeeId,
            String date,
            AttendanceStatus status,
            String managerId,
            String notes
    ) {
        return new AttendanceRecord(
                recordId,
                employeeId,
                LocalDate.parse(date),
                status,
                managerId,
                notes
        );
    }

    private void assertRecordEquals(
            AttendanceRecord expected,
            AttendanceRecord actual
    ) {
        assertEquals(expected.getRecordId(), actual.getRecordId());
        assertEquals(expected.getEmployeeId(), actual.getEmployeeId());
        assertEquals(expected.getAttendanceDate(),
                actual.getAttendanceDate());
        assertEquals(expected.getStatus(), actual.getStatus());
        assertEquals(expected.getRecordedByUserId(),
                actual.getRecordedByUserId());
        assertEquals(expected.getNotes(), actual.getNotes());
    }
}
