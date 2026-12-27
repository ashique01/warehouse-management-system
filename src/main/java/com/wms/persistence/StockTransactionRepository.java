
package com.wms.persistence;

import com.wms.model.transaction.StockIssue;
import com.wms.model.transaction.StockReceipt;
import com.wms.model.transaction.StockTransaction;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class StockTransactionRepository {

    private static final String FILE_NAME = "stock_transactions.csv";

    private static final List<String> HEADER = List.of(
            "transaction_id",
            "product_id",
            "type",
            "quantity",
            "timestamp",
            "performed_by_user_id",
            "reference"
    );

    private final FileManager fileManager;

    public StockTransactionRepository(FileManager fileManager) {
        this.fileManager = Objects.requireNonNull(
                fileManager,
                "FileManager cannot be null."
        );
    }

    public void saveAll(List<StockTransaction> transactions)
            throws IOException {

        Objects.requireNonNull(
                transactions,
                "Transactions cannot be null."
        );

        List<List<String>> records = new ArrayList<>();
        records.add(HEADER);

        Set<String> transactionIds = new HashSet<>();

        for (StockTransaction transaction : transactions) {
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

            String type = transaction.getTransactionType();

            if (!"RECEIPT".equals(type) && !"ISSUE".equals(type)) {
                throw new IllegalArgumentException(
                        "Unsupported stock transaction type: " + type
                );
            }

            records.add(List.of(
                    transaction.getTransactionId(),
                    transaction.getProductId(),
                    type,
                    Integer.toString(transaction.getQuantity()),
                    transaction.getTimestamp().toString(),
                    transaction.getPerformedByUserId(),
                    transaction.getReference()
            ));
        }

        fileManager.writeCsv(FILE_NAME, records);
    }

    public List<StockTransaction> findAll() throws IOException {
        List<List<String>> records =
                fileManager.readCsv(FILE_NAME);

        if (records.isEmpty()) {
            return List.of();
        }

        if (!records.get(0).equals(HEADER)) {
            throw new IllegalStateException(
                    "Invalid stock_transactions.csv header. Expected: "
                            + HEADER
            );
        }

        List<StockTransaction> transactions = new ArrayList<>();
        Set<String> transactionIds = new HashSet<>();

        for (int i = 1; i < records.size(); i++) {
            List<String> row = records.get(i);
            int rowNumber = i + 1;

            try {
                if (row.size() != HEADER.size()) {
                    throw new IllegalArgumentException(
                            "Expected " + HEADER.size()
                                    + " columns but found " + row.size()
                    );
                }

                String id = row.get(0);

                if (!transactionIds.add(id)) {
                    throw new IllegalArgumentException(
                            "Duplicate transaction ID: " + id
                    );
                }

                String productId = row.get(1);
                String type = row.get(2);
                int quantity = Integer.parseInt(row.get(3));
                Instant timestamp = Instant.parse(row.get(4));
                String performedBy = row.get(5);
                String reference = row.get(6);

                StockTransaction transaction = switch (type) {
                    case "RECEIPT" -> new StockReceipt(
                            id,
                            productId,
                            quantity,
                            timestamp,
                            performedBy,
                            reference
                    );

                    case "ISSUE" -> new StockIssue(
                            id,
                            productId,
                            quantity,
                            timestamp,
                            performedBy,
                            reference
                    );

                    default -> throw new IllegalArgumentException(
                            "Unknown stock transaction type: " + type
                    );
                };

                transactions.add(transaction);

            } catch (RuntimeException exception) {
                throw invalidRow(rowNumber, exception.getMessage());
            }
        }

        return List.copyOf(transactions);
    }

    private IllegalStateException invalidRow(
            int rowNumber,
            String reason
    ) {
        return new IllegalStateException(
                "Invalid stock_transactions.csv record at row "
                        + rowNumber + ": " + reason
        );
    }
}
