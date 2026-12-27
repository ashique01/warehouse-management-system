
package com.wms.persistence;

import com.wms.model.points.Penalty;
import com.wms.model.points.PointsTransaction;
import com.wms.model.points.PointsTransactionStatus;
import com.wms.model.points.Reward;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class PointsRepository {

    private static final String FILE_NAME = "points_transactions.csv";

    private static final List<String> HEADER = List.of(
            "transaction_id",
            "employee_id",
            "type",
            "points",
            "reason",
            "created_by_user_id",
            "created_at",
            "status",
            "reviewed_by_user_id",
            "reviewed_at",
            "review_comment"
    );

    private final FileManager fileManager;

    public PointsRepository(FileManager fileManager) {
        this.fileManager = Objects.requireNonNull(
                fileManager,
                "FileManager cannot be null."
        );
    }

    /**
     * Saves all points transactions, replacing existing CSV contents.
     */
    public void saveAll(List<PointsTransaction> transactions)
            throws IOException {

        Objects.requireNonNull(
                transactions,
                "Transactions cannot be null."
        );

        List<List<String>> records = new ArrayList<>();
        records.add(HEADER);

        Set<String> transactionIds = new HashSet<>();

        for (PointsTransaction transaction : transactions) {
            Objects.requireNonNull(
                    transaction,
                    "Transaction list cannot contain null."
            );

            if (!transactionIds.add(transaction.getTransactionId())) {
                throw new IllegalArgumentException(
                        "Duplicate transaction ID: "
                                + transaction.getTransactionId()
                );
            }

            String type = transaction.getType();

            if (!"REWARD".equals(type) && !"PENALTY".equals(type)) {
                throw new IllegalArgumentException(
                        "Unsupported transaction type: " + type
                );
            }

            records.add(List.of(
                    transaction.getTransactionId(),
                    transaction.getEmployeeId(),
                    type,
                    Integer.toString(transaction.getPoints()),
                    transaction.getReason(),
                    transaction.getCreatedByUserId(),
                    transaction.getCreatedAt().toString(),
                    transaction.getStatus().name(),
                    nullToEmpty(transaction.getReviewedByUserId()),
                    transaction.getReviewedAt() == null
                            ? ""
                            : transaction.getReviewedAt().toString(),
                    transaction.getReviewComment()
            ));
        }

        fileManager.writeCsv(FILE_NAME, records);
    }

    /**
     * Loads and validates all points transactions.
     */
    public List<PointsTransaction> findAll() throws IOException {

        List<List<String>> records =
                fileManager.readCsv(FILE_NAME);

        if (records.isEmpty()) {
            return List.of();
        }

        if (!records.get(0).equals(HEADER)) {
            throw new IllegalStateException(
                    "Invalid points_transactions.csv header. Expected: "
                            + HEADER
            );
        }

        List<PointsTransaction> transactions = new ArrayList<>();
        Set<String> transactionIds = new HashSet<>();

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
                String transactionId = row.get(0);
                String employeeId = row.get(1);
                String type = row.get(2);
                int points = Integer.parseInt(row.get(3));
                String reason = row.get(4);
                String createdByUserId = row.get(5);
                Instant createdAt = Instant.parse(row.get(6));

                PointsTransactionStatus status =
                        PointsTransactionStatus.valueOf(row.get(7));

                String reviewedByUserId =
                        emptyToNull(row.get(8));

                Instant reviewedAt = row.get(9).isBlank()
                        ? null
                        : Instant.parse(row.get(9));

                String reviewComment = row.get(10);

                if (!transactionIds.add(transactionId)) {
                    throw new IllegalArgumentException(
                            "Duplicate transaction ID: " + transactionId
                    );
                }

                PointsTransaction transaction = createTransaction(
                        type,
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

                transactions.add(transaction);

            } catch (RuntimeException exception) {
                throw invalidRow(
                        rowNumber,
                        exception.getMessage()
                );
            }
        }

        return List.copyOf(transactions);
    }

    private PointsTransaction createTransaction(
            String type,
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
        return switch (type) {
            case "REWARD" -> new Reward(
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

            case "PENALTY" -> new Penalty(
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

            default -> throw new IllegalArgumentException(
                    "Unknown transaction type: " + type
            );
        };
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private IllegalStateException invalidRow(
            int rowNumber,
            String reason
    ) {
        return new IllegalStateException(
                "Invalid points_transactions.csv record at row "
                        + rowNumber + ": " + reason
        );
    }
}
