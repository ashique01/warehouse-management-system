
package com.wms.model.attendance;

public enum AttendanceStatus {

    PRESENT(100),
    LATE(50),
    ABSENT(0),
    APPROVED_LEAVE(0);

    private final int attendanceCredit;

    AttendanceStatus(int attendanceCredit) {
        this.attendanceCredit = attendanceCredit;
    }

    public int getAttendanceCredit() {
        return attendanceCredit;
    }

    public boolean countsTowardScore() {
        return this != APPROVED_LEAVE;
    }
}
