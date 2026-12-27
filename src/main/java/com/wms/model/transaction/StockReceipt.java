
package com.wms.model.transaction;

import java.time.Instant;

public final class StockReceipt extends StockTransaction {

    public StockReceipt(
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
        return "RECEIPT";
    }
}
