package com.wms.model.points;

import java.time.Instant;
import java.util.Objects;

public abstract class PointsTransaction {

    private final String transactionId;
    private final String employeeId;
    private final int points;
    private final String reason;
    private final String createdByUserId;
    private final Instant createdAt;

    private final PointsTransactionStatus status;
    private final String reviewedByUserId;
    private final Instant reviewedAt;
    private final String reviewComment;

    protected PointsTransaction(
            String transactionId,
            String employeeId,
            int points,
            String reason,
            String createdByUserId,
            Instant createdAt,
            PointsTransactionStatus status,
            String reviewedByUserId,
            Instant reviewedAt,
            String reviewComment
    ) {
        this.transactionId = requireText(transactionId, "Transaction ID");
        this.employeeId = requireText(employeeId, "Employee ID");

        if (points <= 0) {
            throw new IllegalArgumentException(
                    "Points must be greater than zero"
            );
        }

        this.points = points;
        this.reason = requireText(reason, "Transaction reason");
        this.createdByUserId = requireText(
                createdByUserId, "Creator ID"
        );

        this.createdAt = Objects.requireNonNull(createdAt);
        this.status = Objects.requireNonNull(status);

        if (status == PointsTransactionStatus.PENDING_APPROVAL) {
            if (reviewedByUserId != null || reviewedAt != null) {
                throw new IllegalArgumentException(
                        "Pending transactions cannot have review details"
                );
            }
        } else {
            if (reviewedByUserId == null || reviewedAt == null) {
                throw new IllegalArgumentException(
                        "Reviewed transactions require reviewer details"
                );
            }
        }

        this.reviewedByUserId = reviewedByUserId;
        this.reviewedAt = reviewedAt;
        this.reviewComment = reviewComment == null
                ? "" : reviewComment.trim();
    }

    public abstract String getType();

    public abstract PointsTransaction withReview(
            PointsTransactionStatus newStatus,
            String managerId,
            String comment,
            Instant reviewTime
    );

    protected String getTransactionIdValue() {
        return transactionId;
    }

    protected String getEmployeeIdValue() {
        return employeeId;
    }

    protected int getPointsValue() {
        return points;
    }

    protected String getReasonValue() {
        return reason;
    }

    protected String getCreatedByUserIdValue() {
        return createdByUserId;
    }

    protected Instant getCreatedAtValue() {
        return createdAt;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getEmployeeId() {
        return employeeId;
    }

    public int getPoints() {
        return points;
    }

    public String getReason() {
        return reason;
    }

    public String getCreatedByUserId() {
        return createdByUserId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public PointsTransactionStatus getStatus() {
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

    protected static String requireText(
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
}