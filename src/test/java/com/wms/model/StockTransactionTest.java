
package com.wms.model;

import com.wms.model.transaction.StockIssue;
import com.wms.model.transaction.StockReceipt;
import com.wms.model.transaction.StockTransaction;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class StockTransactionTest {

    private final Instant timestamp =
            Instant.parse("2026-12-27T10:00:00Z");

    @Test
    void shouldCreateStockReceipt() {
        StockReceipt receipt = new StockReceipt(
                "TXN001", "P001", 50,
                timestamp, "U001", "Supplier delivery"
        );

        assertEquals("TXN001", receipt.getTransactionId());
        assertEquals("P001", receipt.getProductId());
        assertEquals(50, receipt.getQuantity());
        assertEquals("U001", receipt.getPerformedByUserId());
        assertEquals("RECEIPT", receipt.getTransactionType());
        assertEquals(timestamp, receipt.getTimestamp());
    }

    @Test
    void shouldCreateStockIssue() {
        StockIssue issue = new StockIssue(
                "TXN002", "P001", 10,
                timestamp, "U002", "Department request"
        );

        assertEquals("ISSUE", issue.getTransactionType());
        assertEquals(10, issue.getQuantity());
    }

    @Test
    void shouldSupportPolymorphism() {
        StockTransaction transaction = new StockReceipt(
                "TXN003", "P001", 20,
                timestamp, "U001", "Delivery"
        );

        assertEquals("RECEIPT", transaction.getTransactionType());
    }

    @Test
    void shouldRejectZeroQuantity() {
        assertThrows(IllegalArgumentException.class, () ->
                new StockReceipt(
                        "TXN001", "P001", 0,
                        timestamp, "U001", "Delivery"
                )
        );
    }

    @Test
    void shouldRejectNegativeQuantity() {
        assertThrows(IllegalArgumentException.class, () ->
                new StockIssue(
                        "TXN001", "P001", -5,
                        timestamp, "U001", "Request"
                )
        );
    }

    @Test
    void shouldRejectBlankProductId() {
        assertThrows(IllegalArgumentException.class, () ->
                new StockReceipt(
                        "TXN001", " ", 10,
                        timestamp, "U001", "Delivery"
                )
        );
    }

    @Test
    void shouldRejectNullTimestamp() {
        assertThrows(NullPointerException.class, () ->
                new StockReceipt(
                        "TXN001", "P001", 10,
                        null, "U001", "Delivery"
                )
        );
    }

    @Test
    void shouldRejectBlankUserId() {
        assertThrows(IllegalArgumentException.class, () ->
                new StockIssue(
                        "TXN001", "P001", 10,
                        timestamp, " ", "Request"
                )
        );
    }
}
