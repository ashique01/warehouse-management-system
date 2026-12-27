
package com.wms.service;

import com.wms.concurrent.ApplicationLock;
import com.wms.model.evaluation.Evaluation;
import com.wms.model.evaluation.EvaluationStatus;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public class EvaluationService {

    private static final BigDecimal PERFORMANCE_WEIGHT = new BigDecimal("0.40");

    private static final BigDecimal PRODUCTIVITY_WEIGHT = new BigDecimal("0.35");

    private static final BigDecimal ATTENDANCE_WEIGHT = new BigDecimal("0.25");

    private final AttendanceService attendanceService;

    private final ApplicationLock applicationLock;

    private final Map<String, Evaluation> evaluations = new HashMap<>();

    // One evaluation per employee per week.
    private final Map<String, String> evaluationKeys = new HashMap<>();

    /**
     * Compatibility constructor for standalone usage and existing tests.
     *
     * Production application code should inject the same ApplicationLock
     * used by AttendanceService and the other application services.
     */

    public EvaluationService(AttendanceService attendanceService) {
        this(
                attendanceService,
                Objects.requireNonNull(
                        attendanceService,
                        "Attendance service cannot be null.")
                        .getApplicationLock());
    }

    public EvaluationService(
            AttendanceService attendanceService,
            ApplicationLock applicationLock) {

        this.attendanceService = Objects.requireNonNull(
                attendanceService,
                "Attendance service cannot be null.");

        this.applicationLock = Objects.requireNonNull(
                applicationLock,
                "Application lock cannot be null.");

        if (this.attendanceService.getApplicationLock() != this.applicationLock) {
            throw new IllegalArgumentException(
                    "Evaluation service and attendance service must share the same application lock.");
        }
    }

    // Package-private: used to verify shared lock wiring.
    ApplicationLock getApplicationLock() {
        return applicationLock;
    }

    // ---------- Evaluation creation and review ----------

    public Evaluation createEvaluation(
            User employee,
            LocalDate weekStart,
            BigDecimal performanceScore,
            BigDecimal productivityScore,
            User manager) {
        return applicationLock.write(() -> {
            validateManager(manager);
            validateEmployee(employee);
            validateScore(performanceScore, "Performance");
            validateScore(productivityScore, "Productivity");
            validateWeekStart(weekStart);

            LocalDate weekEnd = weekStart.plusDays(6);

            String employeeId = employee.getId();
            String key = createKey(employeeId, weekStart);

            if (evaluationKeys.containsKey(key)) {
                throw new IllegalArgumentException(
                        "An evaluation already exists for this employee and week");
            }

            BigDecimal attendanceScore = BigDecimal.valueOf(
                    attendanceService.calculateAttendanceScore(
                            employeeId,
                            weekStart,
                            weekEnd))
                    .setScale(2, RoundingMode.HALF_UP);

            BigDecimal finalScore = calculateFinalScore(
                    performanceScore,
                    productivityScore,
                    attendanceScore);

            Evaluation evaluation = new Evaluation(
                    UUID.randomUUID().toString(),
                    employeeId,
                    weekStart,
                    weekEnd,
                    performanceScore,
                    productivityScore,
                    attendanceScore,
                    finalScore,
                    manager.getId(),
                    Instant.now(),
                    EvaluationStatus.PENDING_REVIEW,
                    null,
                    null,
                    "");

            evaluations.put(
                    evaluation.getEvaluationId(), evaluation);

            evaluationKeys.put(
                    key, evaluation.getEvaluationId());

            return evaluation;
        });
    }

    public Evaluation approveEvaluation(
            String evaluationId,
            User manager,
            String comment) {
        return applicationLock.write(() -> {
            validateManager(manager);

            Evaluation evaluation = findRequired(evaluationId);

            Evaluation approved = evaluation.withReview(
                    EvaluationStatus.APPROVED,
                    manager.getId(),
                    comment,
                    Instant.now());

            evaluations.put(
                    approved.getEvaluationId(), approved);

            return approved;
        });
    }

    public Evaluation rejectEvaluation(
            String evaluationId,
            User manager,
            String reason) {
        return applicationLock.write(() -> {
            validateManager(manager);

            if (reason == null || reason.isBlank()) {
                throw new IllegalArgumentException(
                        "A rejection reason is required");
            }

            Evaluation evaluation = findRequired(evaluationId);

            Evaluation rejected = evaluation.withReview(
                    EvaluationStatus.REJECTED,
                    manager.getId(),
                    reason,
                    Instant.now());

            evaluations.put(
                    rejected.getEvaluationId(), rejected);

            return rejected;
        });
    }

    // ---------- Evaluation queries ----------

    public Evaluation findById(String evaluationId) {
        return applicationLock.read(() -> {
            if (evaluationId == null || evaluationId.isBlank()) {
                throw new IllegalArgumentException(
                        "Evaluation ID cannot be empty");
            }

            return evaluations.get(evaluationId.trim());
        });
    }

    public Evaluation findByEmployeeAndWeek(
            String employeeId,
            LocalDate weekStart) {
        return applicationLock.read(() -> {
            String key = createKey(employeeId, weekStart);
            String evaluationId = evaluationKeys.get(key);

            return evaluationId == null
                    ? null
                    : evaluations.get(evaluationId);
        });
    }

    public List<Evaluation> getAllEvaluations() {
        return applicationLock.read(() -> evaluations.values().stream()
                .sorted(Comparator.comparing(
                        Evaluation::getWeekStart))
                .toList());
    }

    public List<Evaluation> getEmployeeEvaluations(
            String employeeId) {
        return applicationLock.read(() -> {
            requireText(employeeId, "Employee ID");

            String id = employeeId.trim();

            return evaluations.values().stream()
                    .filter(e -> e.getEmployeeId().equals(id))
                    .sorted(Comparator.comparing(
                            Evaluation::getWeekStart))
                    .toList();
        });
    }

    public int getEvaluationCount() {
        return applicationLock.read(evaluations::size);
    }

    // ---------- Restore persisted evaluations ----------

    public void restoreEvaluations(
            Collection<Evaluation> restoredEvaluations) {
        applicationLock.write(() -> {
            Objects.requireNonNull(
                    restoredEvaluations,
                    "Restored evaluations cannot be null.");

            if (!evaluations.isEmpty() || !evaluationKeys.isEmpty()) {
                throw new IllegalStateException(
                        "Evaluations can only be restored into an empty service.");
            }

            Map<String, Evaluation> evaluationSnapshot = new HashMap<>();

            Map<String, String> keySnapshot = new HashMap<>();

            for (Evaluation evaluation : restoredEvaluations) {
                Objects.requireNonNull(
                        evaluation,
                        "Restored evaluations cannot contain null.");

                // Enforce the same weekly rules as normal creation.
                validateWeekStart(evaluation.getWeekStart());

                if (!evaluation.getWeekEnd().equals(
                        evaluation.getWeekStart().plusDays(6))) {
                    throw new IllegalArgumentException(
                            "Evaluation period must contain exactly seven days.");
                }

                boolean hasReviewer = evaluation.getReviewedByUserId() != null
                        && !evaluation.getReviewedByUserId().isBlank();

                boolean hasReviewTime = evaluation.getReviewedAt() != null;

                if (evaluation.getStatus() == EvaluationStatus.PENDING_REVIEW) {
                    if (hasReviewer || hasReviewTime) {
                        throw new IllegalArgumentException(
                                "Pending evaluations cannot contain review metadata.");
                    }
                } else {
                    if (!hasReviewer || !hasReviewTime) {
                        throw new IllegalArgumentException(
                                "Reviewed evaluations must contain reviewer and review time.");
                    }
                }

                String evaluationId = evaluation.getEvaluationId();

                String key = createKey(
                        evaluation.getEmployeeId(),
                        evaluation.getWeekStart());

                if (evaluationSnapshot.putIfAbsent(
                        evaluationId, evaluation) != null) {
                    throw new IllegalArgumentException(
                            "Duplicate evaluation ID: " + evaluationId);
                }

                if (keySnapshot.putIfAbsent(
                        key, evaluationId) != null) {
                    throw new IllegalArgumentException(
                            "Duplicate evaluation for employee/week: " + key);
                }
            }

            // Commit only after every record has passed validation.
            evaluations.putAll(evaluationSnapshot);
            evaluationKeys.putAll(keySnapshot);
        });
    }

    // ---------- Private business logic ----------

    private BigDecimal calculateFinalScore(
            BigDecimal performance,
            BigDecimal productivity,
            BigDecimal attendance) {
        return performance.multiply(PERFORMANCE_WEIGHT)
                .add(productivity.multiply(PRODUCTIVITY_WEIGHT))
                .add(attendance.multiply(ATTENDANCE_WEIGHT))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private Evaluation findRequired(String evaluationId) {
        requireText(evaluationId, "Evaluation ID");

        Evaluation evaluation = evaluations.get(evaluationId.trim());

        if (evaluation == null) {
            throw new IllegalArgumentException(
                    "Evaluation not found");
        }

        return evaluation;
    }

    private void validateManager(User manager) {
        if (!(manager instanceof WarehouseManager)
                || !manager.isActive()) {
            throw new IllegalArgumentException(
                    "An active warehouse manager is required");
        }
    }

    private void validateEmployee(User employee) {
        if (!(employee instanceof WarehouseStaff)
                || !employee.isActive()) {
            throw new IllegalArgumentException(
                    "An active warehouse staff member is required");
        }
    }

    private void validateWeekStart(LocalDate weekStart) {
        if (weekStart == null) {
            throw new IllegalArgumentException(
                    "Week start cannot be null");
        }

        if (weekStart.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw new IllegalArgumentException(
                    "Evaluation week must start on Monday");
        }
    }

    private void validateScore(
            BigDecimal score,
            String fieldName) {
        if (score == null
                || score.compareTo(BigDecimal.ZERO) < 0
                || score.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException(
                    fieldName + " score must be between 0 and 100");
        }
    }

    private String createKey(
            String employeeId,
            LocalDate weekStart) {
        requireText(employeeId, "Employee ID");

        if (weekStart == null) {
            throw new IllegalArgumentException(
                    "Week start cannot be null");
        }

        validateWeekStart(weekStart);

        return employeeId.trim() + "|" + weekStart;
    }

    private void requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    fieldName + " cannot be empty");
        }
    }

    boolean referencesUser(String userId) {
        return applicationLock.read(() -> evaluations.values().stream()
                .anyMatch(evaluation -> evaluation.getEmployeeId().equals(userId)
                        || evaluation.getEvaluatedByUserId().equals(userId)
                        || userId.equals(evaluation.getReviewedByUserId())));
    }
}
