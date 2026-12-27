package com.wms.model.evaluation;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

public final class Evaluation {

    private final String evaluationId;
    private final String employeeId;
    private final LocalDate weekStart;
    private final LocalDate weekEnd;

    private final BigDecimal performanceScore;
    private final BigDecimal productivityScore;
    private final BigDecimal attendanceScore;
    private final BigDecimal finalScore;

    private final String evaluatedByUserId;
    private final Instant createdAt;

    private final EvaluationStatus status;
    private final String reviewedByUserId;
    private final Instant reviewedAt;
    private final String reviewComment;

    public Evaluation(
            String evaluationId,
            String employeeId,
            LocalDate weekStart,
            LocalDate weekEnd,
            BigDecimal performanceScore,
            BigDecimal productivityScore,
            BigDecimal attendanceScore,
            BigDecimal finalScore,
            String evaluatedByUserId,
            Instant createdAt,
            EvaluationStatus status,
            String reviewedByUserId,
            Instant reviewedAt,
            String reviewComment
    ) {
        this.evaluationId = requireText(evaluationId, "Evaluation ID");
        this.employeeId = requireText(employeeId, "Employee ID");

        this.weekStart = Objects.requireNonNull(weekStart);
        this.weekEnd = Objects.requireNonNull(weekEnd);

        if (weekStart.isAfter(weekEnd)) {
            throw new IllegalArgumentException("Invalid evaluation week");
        }

        this.performanceScore = validateScore(
                performanceScore, "Performance"
        );

        this.productivityScore = validateScore(
                productivityScore, "Productivity"
        );

        this.attendanceScore = validateScore(
                attendanceScore, "Attendance"
        );

        this.finalScore = validateScore(finalScore, "Final score");

        this.evaluatedByUserId = requireText(
                evaluatedByUserId, "Evaluator ID"
        );

        this.createdAt = Objects.requireNonNull(createdAt);
        this.status = Objects.requireNonNull(status);

        this.reviewedByUserId = reviewedByUserId;
        this.reviewedAt = reviewedAt;
        this.reviewComment = reviewComment == null
                ? "" : reviewComment.trim();
    }

    public Evaluation withReview(
            EvaluationStatus newStatus,
            String managerId,
            String comment,
            Instant reviewTime
    ) {
        if (status != EvaluationStatus.PENDING_REVIEW) {
            throw new IllegalStateException(
                    "Only pending evaluations can be reviewed"
            );
        }

        if (newStatus != EvaluationStatus.APPROVED
                && newStatus != EvaluationStatus.REJECTED) {
            throw new IllegalArgumentException(
                    "Invalid review status"
            );
        }

        return new Evaluation(
                evaluationId,
                employeeId,
                weekStart,
                weekEnd,
                performanceScore,
                productivityScore,
                attendanceScore,
                finalScore,
                evaluatedByUserId,
                createdAt,
                newStatus,
                managerId,
                reviewTime,
                comment
        );
    }

    private static BigDecimal validateScore(
            BigDecimal score,
            String fieldName
    ) {
        Objects.requireNonNull(score, fieldName + " score cannot be null");

        if (score.compareTo(BigDecimal.ZERO) < 0
                || score.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException(
                    fieldName + " score must be between 0 and 100"
            );
        }

        return score;
    }

    private static String requireText(
            String value,
            String fieldName
    ) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    fieldName + " cannot be empty"
            );
        }

        return value.trim();
    }

    public String getEvaluationId() {
        return evaluationId;
    }

    public String getEmployeeId() {
        return employeeId;
    }

    public LocalDate getWeekStart() {
        return weekStart;
    }

    public LocalDate getWeekEnd() {
        return weekEnd;
    }

    public BigDecimal getPerformanceScore() {
        return performanceScore;
    }

    public BigDecimal getProductivityScore() {
        return productivityScore;
    }

    public BigDecimal getAttendanceScore() {
        return attendanceScore;
    }

    public BigDecimal getFinalScore() {
        return finalScore;
    }

    public String getEvaluatedByUserId() {
        return evaluatedByUserId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public EvaluationStatus getStatus() {
        return status;
    }

    public String getReviewedByUserId() {
        return reviewedByUserId;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public String getReviewComment() {
        return reviewComment;
    }
}