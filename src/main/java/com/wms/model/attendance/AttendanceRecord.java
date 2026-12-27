
package com.wms.model.attendance;

import java.time.LocalDate;
import java.util.Objects;

public final class AttendanceRecord {

    private final String recordId;
    private final String employeeId;
    private final LocalDate attendanceDate;
    private final AttendanceStatus status;
    private final String recordedByUserId;
    private final String notes;

    public AttendanceRecord(
            String recordId,
            String employeeId,
            LocalDate attendanceDate,
            AttendanceStatus status,
            String recordedByUserId,
            String notes
    ) {
        this.recordId = requireText(recordId, "Record ID");
        this.employeeId = requireText(employeeId, "Employee ID");
        this.attendanceDate = Objects.requireNonNull(
                attendanceDate, "Attendance date cannot be null"
        );
        this.status = Objects.requireNonNull(
                status, "Attendance status cannot be null"
        );
        this.recordedByUserId = requireText(
                recordedByUserId, "Recorded by user ID"
        );
        this.notes = notes == null ? "" : notes.trim();
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    fieldName + " cannot be empty"
            );
        }

        return value.trim();
    }

    public String getRecordId() {
        return recordId;
    }

    public String getEmployeeId() {
        return employeeId;
    }

    public LocalDate getAttendanceDate() {
        return attendanceDate;
    }

    public AttendanceStatus getStatus() {
        return status;
    }

    public String getRecordedByUserId() {
        return recordedByUserId;
    }

    public String getNotes() {
        return notes;
    }
}
