
package com.wms.service;

import com.wms.concurrent.ApplicationLock;
import com.wms.model.user.User;

import java.util.Objects;

public class UserManagementService {

    private final UserService userService;
    private final InventoryService inventoryService;
    private final AttendanceService attendanceService;
    private final EvaluationService evaluationService;
    private final PointsService pointsService;
    private final ApplicationLock applicationLock;

    public UserManagementService(
            UserService userService,
            InventoryService inventoryService,
            AttendanceService attendanceService,
            EvaluationService evaluationService,
            PointsService pointsService,
            ApplicationLock applicationLock) {

        this.userService = Objects.requireNonNull(
                userService, "User service cannot be null.");

        this.inventoryService = Objects.requireNonNull(
                inventoryService, "Inventory service cannot be null.");

        this.attendanceService = Objects.requireNonNull(
                attendanceService, "Attendance service cannot be null.");

        this.evaluationService = Objects.requireNonNull(
                evaluationService, "Evaluation service cannot be null.");

        this.pointsService = Objects.requireNonNull(
                pointsService, "Points service cannot be null.");

        this.applicationLock = Objects.requireNonNull(
                applicationLock, "Application lock cannot be null.");

        if (this.userService.getApplicationLock() != this.applicationLock
                || this.attendanceService.getApplicationLock() != this.applicationLock
                || this.inventoryService.getApplicationLock() != this.applicationLock
                || this.evaluationService.getApplicationLock() != this.applicationLock
                || this.pointsService.getApplicationLock() != this.applicationLock) {

            throw new IllegalArgumentException(
                    "All application services must share the same application lock.");
        }
    }

    public void deleteUser(String userId) {
        applicationLock.write(() -> {
            User user = userService.findById(userId);
            String validatedId = user.getId();

            boolean referenced = inventoryService.referencesUser(validatedId)
                    || attendanceService.referencesUser(validatedId)
                    || evaluationService.referencesUser(validatedId)
                    || pointsService.referencesUser(validatedId);

            if (referenced) {
                throw new IllegalStateException(
                        "Cannot delete user " + validatedId
                                + " because historical records reference this user. "
                                + "Deactivate the user instead.");
            }

            userService.deleteUser(validatedId);
        });
    }
}
