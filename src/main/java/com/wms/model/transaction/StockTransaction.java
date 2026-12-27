
package com.wms.model.transaction;

import java.time.Instant;
import java.util.Objects;

public abstract class StockTransaction {

    private final String transactionId;
    private final String productId;
    private final int quantity;
    private final Instant timestamp;
    private final String performedByUserId;
    private final String reference;

    protected StockTransaction(
            String transactionId,
            String productId,
            int quantity,
            Instant timestamp,
            String performedByUserId,
            String reference
    ) {
        this.transactionId = requireText(
                transactionId, "Transaction ID"
        );
        this.productId = requireText(productId, "Product ID");
        this.performedByUserId = requireText(
                performedByUserId, "User ID"
        );

        if (quantity <= 0) {
            throw new IllegalArgumentException(
                    "Transaction quantity must be greater than zero"
            );
        }

        this.quantity = quantity;
        this.timestamp = Objects.requireNonNull(
                timestamp, "Timestamp cannot be null"
        );
        this.reference = requireText(reference, "Reference");
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    fieldName + " cannot be empty"
            );
        }

        return value.trim();
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getProductId() {
        return productId;
    }

    public int getQuantity() {
        return quantity;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public String getPerformedByUserId() {
        return performedByUserId;
    }

    public String getReference() {
        return reference;
    }

    public abstract String getTransactionType();

    @Override
    public String toString() {
        return "StockTransaction{" +
                "transactionId='" + transactionId + '\'' +
                ", productId='" + productId + '\'' +
                ", quantity=" + quantity +
                ", timestamp=" + timestamp +
                ", performedByUserId='" + performedByUserId + '\'' +
                ", reference='" + reference + '\'' +
                ", type='" + getTransactionType() + '\'' +
                '}';
    }
}
