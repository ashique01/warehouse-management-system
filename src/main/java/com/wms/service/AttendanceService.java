
package com.wms.service;

import com.wms.concurrent.ApplicationLock;
import com.wms.model.attendance.AttendanceRecord;
import com.wms.model.attendance.AttendanceStatus;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public class AttendanceService {

    private final Map<String, AttendanceRecord> records = new HashMap<>();

    // Key format: employeeId + "|" + attendanceDate
    private final Map<String, String> recordKeys = new HashMap<>();

    private final ApplicationLock applicationLock;

    /**
     * Creates an isolated attendance service.
     * Production application code should inject the shared ApplicationLock.
     */
    public AttendanceService() {
        this(new ApplicationLock());
    }

    public AttendanceService(ApplicationLock applicationLock) {
        this.applicationLock = Objects.requireNonNull(
                applicationLock,
                "Application lock cannot be null.");
    }

    // Package-private: used to verify shared lock wiring.
    ApplicationLock getApplicationLock() {
        return applicationLock;
    }

    // ---------- Attendance CRUD ----------

    public AttendanceRecord recordAttendance(
            String employeeId,
            LocalDate date,
            AttendanceStatus status,
            String recordedByUserId,
            String notes) {
        return applicationLock.write(() -> {
            requireText(employeeId, "Employee ID");

            String key = createKey(employeeId, date);

            if (recordKeys.containsKey(key)) {
                throw new IllegalArgumentException(
                        "Attendance already recorded for this employee and date");
            }

            AttendanceRecord record = new AttendanceRecord(
                    UUID.randomUUID().toString(),
                    employeeId,
                    date,
                    status,
                    recordedByUserId,
                    notes);

            records.put(record.getRecordId(), record);
            recordKeys.put(key, record.getRecordId());

            return record;
        });
    }

    public AttendanceRecord updateAttendance(
            String employeeId,
            LocalDate date,
            AttendanceStatus newStatus,
            String recordedByUserId,
            String notes) {
        return applicationLock.write(() -> {
            String key = createKey(employeeId, date);
            String existingRecordId = recordKeys.get(key);

            if (existingRecordId == null) {
                throw new IllegalArgumentException(
                        "Attendance record not found");
            }

            AttendanceRecord updated = new AttendanceRecord(
                    existingRecordId,
                    employeeId,
                    date,
                    newStatus,
                    recordedByUserId,
                    notes);

            records.put(existingRecordId, updated);

            return updated;
        });
    }

    public AttendanceRecord findAttendance(
            String employeeId,
            LocalDate date) {
        return applicationLock.read(() -> {
            String key = createKey(employeeId, date);
            String recordId = recordKeys.get(key);

            return recordId == null ? null : records.get(recordId);
        });
    }

    public List<AttendanceRecord> getAllRecords() {
        return applicationLock.read(() -> records.values().stream()
                .sorted(Comparator.comparing(
                        AttendanceRecord::getAttendanceDate))
                .toList());
    }

    public List<AttendanceRecord> getEmployeeRecords(
            String employeeId,
            LocalDate startDate,
            LocalDate endDate) {
        return applicationLock.read(() -> {
            requireText(employeeId, "Employee ID");
            validateDateRange(startDate, endDate);

            String id = employeeId.trim();

            return records.values().stream()
                    .filter(record -> record.getEmployeeId().equals(id))
                    .filter(record -> !record.getAttendanceDate().isBefore(startDate)
                            && !record.getAttendanceDate().isAfter(endDate))
                    .sorted(Comparator.comparing(
                            AttendanceRecord::getAttendanceDate))
                    .toList();
        });
    }

    public double calculateAttendanceScore(
            String employeeId,
            LocalDate startDate,
            LocalDate endDate) {
        return applicationLock.read(() -> {
            List<AttendanceRecord> employeeRecords = getEmployeeRecords(employeeId, startDate, endDate);

            int totalCredit = 0;
            int eligibleDays = 0;

            for (AttendanceRecord record : employeeRecords) {
                AttendanceStatus status = record.getStatus();

                if (!status.countsTowardScore()) {
                    continue;
                }

                totalCredit += status.getAttendanceCredit();
                eligibleDays++;
            }

            if (eligibleDays == 0) {
                throw new IllegalStateException(
                        "Cannot calculate attendance score: "
                                + "no eligible attendance records");
            }

            return (double) totalCredit / eligibleDays;
        });
    }

    public int getRecordCount() {
        return applicationLock.read(records::size);
    }

    // ---------- Restore persisted attendance ----------

    public void restoreAttendance(
            Collection<AttendanceRecord> restoredRecords) {
        applicationLock.write(() -> {
            Objects.requireNonNull(
                    restoredRecords,
                    "Restored attendance records cannot be null.");

            if (!records.isEmpty() || !recordKeys.isEmpty()) {
                throw new IllegalStateException(
                        "Attendance can only be restored into an empty service.");
            }

            Map<String, AttendanceRecord> recordSnapshot = new HashMap<>();

            Map<String, String> keySnapshot = new HashMap<>();

            for (AttendanceRecord record : restoredRecords) {
                Objects.requireNonNull(
                        record,
                        "Restored attendance cannot contain null records.");

                String recordId = record.getRecordId();

                String attendanceKey = createKey(record.getEmployeeId(),
                        record.getAttendanceDate());

                if (recordSnapshot.putIfAbsent(
                        recordId, record) != null) {
                    throw new IllegalArgumentException(
                            "Duplicate attendance record ID: " + recordId);
                }

                if (keySnapshot.putIfAbsent(
                        attendanceKey, recordId) != null) {
                    throw new IllegalArgumentException(
                            "Duplicate attendance for employee/date: "
                                    + attendanceKey);
                }
            }

            // Commit only after all records have passed validation.
            records.putAll(recordSnapshot);
            recordKeys.putAll(keySnapshot);
        });
    }

    // ---------- Private validation helpers ----------

    private String createKey(String employeeId, LocalDate date) {
        requireText(employeeId, "Employee ID");

        if (date == null) {
            throw new IllegalArgumentException(
                    "Attendance date cannot be null");
        }

        return employeeId.trim() + "|" + date;
    }

    private void validateDateRange(
            LocalDate startDate,
            LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException(
                    "Date range cannot contain null values");
        }

        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException(
                    "Start date cannot be after end date");
        }
    }

    private void requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    fieldName + " cannot be empty");
        }
    }

    boolean referencesUser(String userId) {
        return applicationLock
                .read(() -> records.values().stream().anyMatch(record -> record.getEmployeeId().equals(userId)
                        || record.getRecordedByUserId().equals(userId)));
    }
}
