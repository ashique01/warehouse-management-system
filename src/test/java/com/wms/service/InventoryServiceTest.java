
package com.wms.service;

import com.wms.model.inventory.Product;
import com.wms.model.transaction.StockIssue;
import com.wms.model.transaction.StockReceipt;
import com.wms.model.transaction.StockTransaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InventoryServiceTest {

    private InventoryService inventoryService;

    @BeforeEach
    void setUp() {
        inventoryService = new InventoryService();
        inventoryService.addProduct(createProduct());
    }

    private Product createProduct() {
        return new Product(
                "P001",
                "Keyboard",
                "Electronics",
                new BigDecimal("49.99"),
                20,
                5);
    }

    @Test
    void shouldAddAndFindProduct() {
        Product product = inventoryService.findProductById("P001");

        assertNotNull(product);
        assertEquals("Keyboard", product.getName());
    }

    @Test
    void shouldRejectDuplicateProductId() {
        assertThrows(
                IllegalArgumentException.class,
                () -> inventoryService.addProduct(createProduct()));
    }

    @Test
    void shouldReturnAllProducts() {
        assertEquals(1, inventoryService.getAllProducts().size());
    }

    @Test
    void shouldSearchProductsByName() {
        List<Product> results = inventoryService.searchProductsByName("key");

        assertEquals(1, results.size());
        assertEquals("P001", results.get(0).getId());
    }

    @Test
    void shouldSearchProductsByCategory() {
        List<Product> results = inventoryService.searchProductsByCategory("electronics");

        assertEquals(1, results.size());
    }

    @Test
    void shouldUpdateProductDetails() {
        Product updated = inventoryService.updateProduct(
                "P001",
                "Mechanical Keyboard",
                "Accessories",
                new BigDecimal("79.99"),
                10);

        assertEquals("Mechanical Keyboard", updated.getName());
        assertEquals(20, updated.getQuantity());
    }

    @Test
    void shouldReceiveStockAndCreateReceipt() {
        StockReceipt receipt = inventoryService.receiveStock(
                "P001", 15, "U001", "Supplier delivery");

        assertEquals(35,
                inventoryService.findProductById("P001").getQuantity());

        assertEquals("P001", receipt.getProductId());
        assertEquals(15, receipt.getQuantity());
        assertEquals(1, inventoryService.getTransactionCount());
    }

    @Test
    void shouldIssueStockAndCreateIssueTransaction() {
        StockIssue issue = inventoryService.issueStock(
                "P001", 5, "U001", "Department request");

        assertEquals(15,
                inventoryService.findProductById("P001").getQuantity());

        assertEquals(5, issue.getQuantity());
        assertEquals("ISSUE", issue.getTransactionType());
        assertEquals(1, inventoryService.getTransactionCount());
    }

    @Test
    void shouldRejectIssueWhenStockIsInsufficient() {
        assertThrows(
                IllegalArgumentException.class,
                () -> inventoryService.issueStock(
                        "P001", 25, "U001", "Department request"));

        assertEquals(20,
                inventoryService.findProductById("P001").getQuantity());

        assertEquals(0, inventoryService.getTransactionCount());
    }

    @Test
    void shouldRejectZeroQuantityReceipt() {
        assertThrows(
                IllegalArgumentException.class,
                () -> inventoryService.receiveStock(
                        "P001", 0, "U001", "Delivery"));

        assertEquals(20,
                inventoryService.findProductById("P001").getQuantity());

        assertEquals(0, inventoryService.getTransactionCount());
    }

    @Test
    void shouldRejectOperationForUnknownProduct() {
        assertThrows(
                IllegalArgumentException.class,
                () -> inventoryService.receiveStock(
                        "UNKNOWN", 10, "U001", "Delivery"));
    }

    @Test
    void shouldRejectStockOperationForInactiveProduct() {
        inventoryService.updateProductStatus("P001", false);

        assertThrows(
                IllegalArgumentException.class,
                () -> inventoryService.receiveStock(
                        "P001", 10, "U001", "Delivery"));

        assertEquals(20,
                inventoryService.findProductById("P001").getQuantity());

        assertEquals(0, inventoryService.getTransactionCount());
    }

    @Test
    void shouldReturnProductTransactionHistory() {
        inventoryService.receiveStock(
                "P001", 10, "U001", "Delivery");

        inventoryService.issueStock(
                "P001", 5, "U002", "Department request");

        List<StockTransaction> history = inventoryService.getTransactionsForProduct("P001");

        assertEquals(2, history.size());
        assertEquals("RECEIPT", history.get(0).getTransactionType());
        assertEquals("ISSUE", history.get(1).getTransactionType());
    }

    @Test
    void shouldReturnImmutableTransactionHistory() {
        inventoryService.receiveStock(
                "P001", 10, "U001", "Delivery");

        List<StockTransaction> history = inventoryService.getAllTransactions();

        assertThrows(
                UnsupportedOperationException.class,
                () -> history.clear());
    }

    @Test
    void shouldNotDeleteProductWithStock() {
        assertFalse(inventoryService.deleteProduct("P001"));
        assertNotNull(inventoryService.findProductById("P001"));
    }

    @Test
    void shouldNotDeleteProductWithTransactionHistory() {
        inventoryService.receiveStock(
                "P001", 10, "U001", "Delivery");

        inventoryService.issueStock(
                "P001", 30, "U001", "Clear remaining stock");

        assertFalse(inventoryService.deleteProduct("P001"));
    }

    @Test
    void shouldDeleteUnusedProductWithZeroStock() {
        Product emptyProduct = new Product(
                "P002",
                "Mouse",
                "Electronics",
                new BigDecimal("25.00"),
                0,
                5);

        inventoryService.addProduct(emptyProduct);

        assertTrue(inventoryService.deleteProduct("P002"));
        assertNull(inventoryService.findProductById("P002"));
    }

    @Test
    void shouldRestoreProductsAndTransactionHistory() {
        InventoryService restoredService = new InventoryService();

        Product restoredProduct = Product.restore(
                "P001",
                "Keyboard",
                "Electronics",
                new BigDecimal("49.99"),
                35,
                5,
                true);

        StockReceipt receipt = new StockReceipt(
                "TX001",
                "P001",
                15,
                java.time.Instant.parse("2026-12-27T10:00:00Z"),
                "U001",
                "Supplier delivery");

        StockIssue issue = new StockIssue(
                "TX002",
                "P001",
                5,
                java.time.Instant.parse("2026-12-27T11:00:00Z"),
                "U001",
                "Department request");

        restoredService.restoreInventory(
                List.of(restoredProduct),
                List.of(receipt, issue));

        assertEquals(1, restoredService.getProductCount());
        assertEquals(2, restoredService.getTransactionCount());

        assertEquals(
                35,
                restoredService.findProductById("P001").getQuantity());

        assertEquals(
                "RECEIPT",
                restoredService.getAllTransactions()
                        .get(0).getTransactionType());

        assertEquals(
                "ISSUE",
                restoredService.getAllTransactions()
                        .get(1).getTransactionType());
    }

    @Test
    void shouldRejectRestorationWithDuplicateProductIds() {
        InventoryService restoredService = new InventoryService();

        Product first = createProduct();

        Product duplicate = Product.restore(
                "P001",
                "Different Keyboard",
                "Electronics",
                new BigDecimal("59.99"),
                10,
                5,
                true);

        assertThrows(
                IllegalArgumentException.class,
                () -> restoredService.restoreInventory(
                        List.of(first, duplicate),
                        List.of()));

        assertEquals(0, restoredService.getProductCount());
        assertEquals(0, restoredService.getTransactionCount());
    }

    @Test
    void shouldRejectTransactionsForUnknownProducts() {
        InventoryService restoredService = new InventoryService();

        StockReceipt receipt = new StockReceipt(
                "TX001",
                "UNKNOWN",
                10,
                java.time.Instant.parse("2026-12-27T10:00:00Z"),
                "U001",
                "Supplier delivery");

        assertThrows(
                IllegalArgumentException.class,
                () -> restoredService.restoreInventory(
                        List.of(createProduct()),
                        List.of(receipt)));

        assertEquals(0, restoredService.getProductCount());
        assertEquals(0, restoredService.getTransactionCount());
    }

    @Test
    void shouldRejectDuplicateTransactionIds() {
        InventoryService restoredService = new InventoryService();

        StockReceipt receipt = new StockReceipt(
                "TX001",
                "P001",
                10,
                java.time.Instant.parse("2026-12-27T10:00:00Z"),
                "U001",
                "First receipt");

        StockIssue issue = new StockIssue(
                "TX001",
                "P001",
                5,
                java.time.Instant.parse("2026-12-27T11:00:00Z"),
                "U001",
                "Duplicate transaction ID");

        assertThrows(
                IllegalArgumentException.class,
                () -> restoredService.restoreInventory(
                        List.of(createProduct()),
                        List.of(receipt, issue)));

        assertEquals(0, restoredService.getProductCount());
        assertEquals(0, restoredService.getTransactionCount());
    }

    @Test
    void shouldRejectRestorationIntoNonEmptyInventory() {
        InventoryService restoredService = new InventoryService();

        restoredService.addProduct(createProduct());

        assertThrows(
                IllegalStateException.class,
                () -> restoredService.restoreInventory(
                        List.of(),
                        List.of()));

        assertEquals(1, restoredService.getProductCount());
    }
}
