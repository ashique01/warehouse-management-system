package com.wms.model.points;

import java.time.Instant;

public final class Penalty extends PointsTransaction {

    public Penalty(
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
        super(
                transactionId,
                employeeId,
                points,
                reason,
                createdByUserId,
                createdAt,
                status,
                reviewedByUserId,
                reviewedAt,
                reviewComment
        );
    }

    @Override
    public String getType() {
        return "PENALTY";
    }

    @Override
    public Penalty withReview(
            PointsTransactionStatus newStatus,
            String managerId,
            String comment,
            Instant reviewTime
    ) {
        if (getStatus() != PointsTransactionStatus.PENDING_APPROVAL) {
            throw new IllegalStateException(
                    "Only pending transactions can be reviewed"
            );
        }

        if (newStatus != PointsTransactionStatus.APPROVED
                && newStatus != PointsTransactionStatus.REJECTED) {
            throw new IllegalArgumentException(
                    "Invalid transaction review status"
            );
        }

        return new Penalty(
                getTransactionIdValue(),
                getEmployeeIdValue(),
                getPointsValue(),
                getReasonValue(),
                getCreatedByUserIdValue(),
                getCreatedAtValue(),
                newStatus,
                managerId,
                reviewTime,
                comment
        );
    }
}