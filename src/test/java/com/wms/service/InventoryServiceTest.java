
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
                5
        );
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
                () -> inventoryService.addProduct(createProduct())
        );
    }

    @Test
    void shouldReturnAllProducts() {
        assertEquals(1, inventoryService.getAllProducts().size());
    }

    @Test
    void shouldSearchProductsByName() {
        List<Product> results =
                inventoryService.searchProductsByName("key");

        assertEquals(1, results.size());
        assertEquals("P001", results.get(0).getId());
    }

    @Test
    void shouldSearchProductsByCategory() {
        List<Product> results =
                inventoryService.searchProductsByCategory("electronics");

        assertEquals(1, results.size());
    }

    @Test
    void shouldUpdateProductDetails() {
        Product updated = inventoryService.updateProduct(
                "P001",
                "Mechanical Keyboard",
                "Accessories",
                new BigDecimal("79.99"),
                10
        );

        assertEquals("Mechanical Keyboard", updated.getName());
        assertEquals(20, updated.getQuantity());
    }

    @Test
    void shouldReceiveStockAndCreateReceipt() {
        StockReceipt receipt = inventoryService.receiveStock(
                "P001", 15, "U001", "Supplier delivery"
        );

        assertEquals(35,
                inventoryService.findProductById("P001").getQuantity());

        assertEquals("P001", receipt.getProductId());
        assertEquals(15, receipt.getQuantity());
        assertEquals(1, inventoryService.getTransactionCount());
    }

    @Test
    void shouldIssueStockAndCreateIssueTransaction() {
        StockIssue issue = inventoryService.issueStock(
                "P001", 5, "U001", "Department request"
        );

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
                        "P001", 25, "U001", "Department request"
                )
        );

        assertEquals(20,
                inventoryService.findProductById("P001").getQuantity());

        assertEquals(0, inventoryService.getTransactionCount());
    }

    @Test
    void shouldRejectZeroQuantityReceipt() {
        assertThrows(
                IllegalArgumentException.class,
                () -> inventoryService.receiveStock(
                        "P001", 0, "U001", "Delivery"
                )
        );

        assertEquals(20,
                inventoryService.findProductById("P001").getQuantity());

        assertEquals(0, inventoryService.getTransactionCount());
    }

    @Test
    void shouldRejectOperationForUnknownProduct() {
        assertThrows(
                IllegalArgumentException.class,
                () -> inventoryService.receiveStock(
                        "UNKNOWN", 10, "U001", "Delivery"
                )
        );
    }

    @Test
    void shouldRejectStockOperationForInactiveProduct() {
        inventoryService.updateProductStatus("P001", false);

        assertThrows(
                IllegalArgumentException.class,
                () -> inventoryService.receiveStock(
                        "P001", 10, "U001", "Delivery"
                )
        );

        assertEquals(20,
                inventoryService.findProductById("P001").getQuantity());

        assertEquals(0, inventoryService.getTransactionCount());
    }

    @Test
    void shouldReturnProductTransactionHistory() {
        inventoryService.receiveStock(
                "P001", 10, "U001", "Delivery"
        );

        inventoryService.issueStock(
                "P001", 5, "U002", "Department request"
        );

        List<StockTransaction> history =
                inventoryService.getTransactionsForProduct("P001");

        assertEquals(2, history.size());
        assertEquals("RECEIPT", history.get(0).getTransactionType());
        assertEquals("ISSUE", history.get(1).getTransactionType());
    }

    @Test
    void shouldReturnImmutableTransactionHistory() {
        inventoryService.receiveStock(
                "P001", 10, "U001", "Delivery"
        );

        List<StockTransaction> history =
                inventoryService.getAllTransactions();

        assertThrows(
                UnsupportedOperationException.class,
                () -> history.clear()
        );
    }

    @Test
    void shouldNotDeleteProductWithStock() {
        assertFalse(inventoryService.deleteProduct("P001"));
        assertNotNull(inventoryService.findProductById("P001"));
    }

    @Test
    void shouldNotDeleteProductWithTransactionHistory() {
        inventoryService.receiveStock(
                "P001", 10, "U001", "Delivery"
        );

        inventoryService.issueStock(
                "P001", 30, "U001", "Clear remaining stock"
        );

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
                5
        );

        inventoryService.addProduct(emptyProduct);

        assertTrue(inventoryService.deleteProduct("P002"));
        assertNull(inventoryService.findProductById("P002"));
    }
}
