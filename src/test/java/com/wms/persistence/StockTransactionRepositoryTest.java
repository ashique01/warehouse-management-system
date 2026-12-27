
package com.wms.persistence;

import com.wms.model.transaction.StockIssue;
import com.wms.model.transaction.StockReceipt;
import com.wms.model.transaction.StockTransaction;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StockTransactionRepositoryTest {

    @TempDir
    Path temporaryDirectory;

    private StockTransactionRepository repository;

    @BeforeEach
    void setUp() {
        repository = new StockTransactionRepository(
                new FileManager(temporaryDirectory)
        );
    }

    @Test
    void shouldSaveAndLoadBothTransactionTypes()
            throws IOException {

        Instant timestamp = Instant.parse(
                "2026-12-27T10:00:00Z"
        );

        List<StockTransaction> transactions = List.of(
                new StockReceipt(
                        "TX001", "P001", 10,
                        timestamp, "U002", "Initial stock"
                ),
                new StockIssue(
                        "TX002", "P001", 2,
                        timestamp, "U003", "Order 1001"
                )
        );

        repository.saveAll(transactions);

        List<StockTransaction> loaded = repository.findAll();

        assertEquals(2, loaded.size());

        assertInstanceOf(StockReceipt.class, loaded.get(0));
        assertInstanceOf(StockIssue.class, loaded.get(1));

        assertEquals("RECEIPT", loaded.get(0).getTransactionType());
        assertEquals("ISSUE", loaded.get(1).getTransactionType());
    }

    @Test
    void shouldPreserveTransactionProperties()
            throws IOException {

        Instant timestamp = Instant.parse(
                "2026-12-27T10:15:30Z"
        );

        StockReceipt original = new StockReceipt(
                "TX001",
                "P001",
                15,
                timestamp,
                "U002",
                "Supplier delivery, batch A"
        );

        repository.saveAll(List.of(original));

        StockTransaction loaded = repository.findAll().get(0);

        assertEquals(original.getTransactionId(),
                loaded.getTransactionId());
        assertEquals(original.getProductId(),
                loaded.getProductId());
        assertEquals(original.getQuantity(),
                loaded.getQuantity());
        assertEquals(original.getTimestamp(),
                loaded.getTimestamp());
        assertEquals(original.getPerformedByUserId(),
                loaded.getPerformedByUserId());
        assertEquals(original.getReference(),
                loaded.getReference());
    }

    @Test
    void shouldPreserveSpecialCharacters() throws IOException {
        StockReceipt original = new StockReceipt(
                "TX001",
                "P001",
                10,
                Instant.parse("2026-12-27T10:00:00Z"),
                "U002",
                "Supplier, \"Warehouse A\""
        );

        repository.saveAll(List.of(original));

        assertEquals(
                original.getReference(),
                repository.findAll().get(0).getReference()
        );
    }

    @Test
    void shouldReturnEmptyListWhenFileDoesNotExist()
            throws IOException {
        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    void shouldRejectDuplicateIdsBeforeWriting()
            throws IOException {

        StockReceipt original = new StockReceipt(
                "TX001", "P001", 10,
                Instant.now(), "U002", "Original"
        );

        repository.saveAll(List.of(original));

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.saveAll(List.of(
                        original,
                        new StockIssue(
                                "TX001", "P001", 2,
                                Instant.now(), "U003", "Duplicate"
                        )
                ))
        );

        assertEquals(
                1,
                repository.findAll().size()
        );
    }

    @Test
    void shouldRejectUnknownTransactionType()
            throws IOException {

        Files.writeString(
                temporaryDirectory.resolve("stock_transactions.csv"),
                "transaction_id,product_id,type,quantity,timestamp,"
                        + "performed_by_user_id,reference\n"
                        + "TX001,P001,UNKNOWN,10,"
                        + "2026-12-27T10:00:00Z,U002,Test\n"
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectInvalidTimestamp()
            throws IOException {

        Files.writeString(
                temporaryDirectory.resolve("stock_transactions.csv"),
                "transaction_id,product_id,type,quantity,timestamp,"
                        + "performed_by_user_id,reference\n"
                        + "TX001,P001,RECEIPT,10,not-a-date,U002,Test\n"
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectInvalidQuantity()
            throws IOException {

        Files.writeString(
                temporaryDirectory.resolve("stock_transactions.csv"),
                "transaction_id,product_id,type,quantity,timestamp,"
                        + "performed_by_user_id,reference\n"
                        + "TX001,P001,RECEIPT,0,"
                        + "2026-12-27T10:00:00Z,U002,Test\n"
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }
}
