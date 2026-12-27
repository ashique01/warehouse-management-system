
package com.wms.persistence;

import com.wms.model.attendance.AttendanceRecord;
import com.wms.model.attendance.AttendanceStatus;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class AttendanceRepository {

    private static final String FILE_NAME = "attendance.csv";

    private static final List<String> HEADER = List.of(
            "record_id",
            "employee_id",
            "attendance_date",
            "status",
            "recorded_by_user_id",
            "notes"
    );

    private final FileManager fileManager;

    public AttendanceRepository(FileManager fileManager) {
        this.fileManager = Objects.requireNonNull(
                fileManager,
                "FileManager cannot be null."
        );
    }

    /**
     * Identifies one employee's attendance on a particular date.
     */
    private record AttendanceKey(
            String employeeId,
            LocalDate attendanceDate
    ) {
    }

    /**
     * Saves all attendance records, replacing existing CSV contents.
     */
    public void saveAll(List<AttendanceRecord> attendanceRecords)
            throws IOException {

        Objects.requireNonNull(
                attendanceRecords,
                "Attendance records cannot be null."
        );

        List<List<String>> records = new ArrayList<>();
        records.add(HEADER);

        Set<String> recordIds = new HashSet<>();
        Set<AttendanceKey> employeeDates = new HashSet<>();

        for (AttendanceRecord record : attendanceRecords) {
            Objects.requireNonNull(
                    record,
                    "Attendance records cannot contain null."
            );

            if (!recordIds.add(record.getRecordId())) {
                throw new IllegalArgumentException(
                        "Duplicate attendance record ID: "
                                + record.getRecordId()
                );
            }

            AttendanceKey key = new AttendanceKey(
                    record.getEmployeeId(),
                    record.getAttendanceDate()
            );

            if (!employeeDates.add(key)) {
                throw new IllegalArgumentException(
                        "Duplicate attendance date for employee "
                                + record.getEmployeeId()
                                + " on " + record.getAttendanceDate()
                );
            }

            records.add(List.of(
                    record.getRecordId(),
                    record.getEmployeeId(),
                    record.getAttendanceDate().toString(),
                    record.getStatus().name(),
                    record.getRecordedByUserId(),
                    record.getNotes()
            ));
        }

        fileManager.writeCsv(FILE_NAME, records);
    }

    /**
     * Loads and validates all attendance records.
     */
    public List<AttendanceRecord> findAll() throws IOException {

        List<List<String>> records =
                fileManager.readCsv(FILE_NAME);

        if (records.isEmpty()) {
            return List.of();
        }

        if (!records.get(0).equals(HEADER)) {
            throw new IllegalStateException(
                    "Invalid attendance.csv header. Expected: " + HEADER
            );
        }

        List<AttendanceRecord> attendanceRecords =
                new ArrayList<>();

        Set<String> recordIds = new HashSet<>();
        Set<AttendanceKey> employeeDates = new HashSet<>();

        for (int i = 1; i < records.size(); i++) {
            List<String> row = records.get(i);
            int rowNumber = i + 1;

            if (row.size() != HEADER.size()) {
                throw invalidRow(
                        rowNumber,
                        "Expected " + HEADER.size()
                                + " columns but found " + row.size()
                );
            }

            try {
                String recordId = row.get(0);
                String employeeId = row.get(1);
                LocalDate attendanceDate =
                        LocalDate.parse(row.get(2));
                AttendanceStatus status =
                        AttendanceStatus.valueOf(row.get(3));
                String recordedByUserId = row.get(4);
                String notes = row.get(5);

                if (!recordIds.add(recordId)) {
                    throw new IllegalArgumentException(
                            "Duplicate attendance record ID: "
                                    + recordId
                    );
                }

                AttendanceKey key = new AttendanceKey(
                        employeeId.trim(),
                        attendanceDate
                );

                if (!employeeDates.add(key)) {
                    throw new IllegalArgumentException(
                            "Duplicate attendance date for employee "
                                    + employeeId
                                    + " on " + attendanceDate
                    );
                }

                AttendanceRecord attendanceRecord =
                        new AttendanceRecord(
                                recordId,
                                employeeId,
                                attendanceDate,
                                status,
                                recordedByUserId,
                                notes
                        );

                attendanceRecords.add(attendanceRecord);

            } catch (RuntimeException exception) {
                throw invalidRow(
                        rowNumber,
                        exception.getMessage()
                );
            }
        }

        return List.copyOf(attendanceRecords);
    }

    private IllegalStateException invalidRow(
            int rowNumber,
            String reason
    ) {
        return new IllegalStateException(
                "Invalid attendance.csv record at row "
                        + rowNumber + ": " + reason
        );
    }
}
