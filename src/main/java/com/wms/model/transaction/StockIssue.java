
package com.wms.model.transaction;

import java.time.Instant;

public final class StockIssue extends StockTransaction {

    public StockIssue(
            String transactionId,
            String productId,
            int quantity,
            Instant timestamp,
            String performedByUserId,
            String reference
    ) {
        super(
                transactionId,
                productId,
                quantity,
                timestamp,
                performedByUserId,
                reference
        );
    }

    @Override
    public String getTransactionType() {
        return "ISSUE";
    }
}
