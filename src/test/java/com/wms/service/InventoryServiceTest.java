
package com.wms.service;

import com.wms.model.inventory.Product;
import com.wms.model.transaction.StockIssue;
import com.wms.model.transaction.StockReceipt;
import com.wms.model.transaction.StockTransaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.wms.concurrent.ApplicationLock;
import com.wms.model.user.Admin;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;

import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class InventoryServiceTest {

    private InventoryService inventoryService;
    private UserService userService;
    private ApplicationLock applicationLock;

    @BeforeEach
    void setUp() {
        applicationLock = new ApplicationLock();
        userService = new UserService(applicationLock);

        userService.addUser(
                new Admin("U001", "System Admin", "admin@test.com"));

        userService.addUser(
                new WarehouseStaff("U002", "Warehouse Staff", "staff@test.com"));

        userService.addUser(
                new WarehouseManager(
                        "MGR001", "Warehouse Manager", "manager@test.com"));

        inventoryService = createInventoryService();
        inventoryService.addProduct(createProduct());
    }

    private InventoryService createInventoryService() {
        return new InventoryService(userService, applicationLock);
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
    void shouldRejectDifferentApplicationLock() {
        ApplicationLock differentLock = new ApplicationLock();

        assertThrows(
                IllegalArgumentException.class,
                () -> new InventoryService(userService, differentLock));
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
    void shouldMaintainConsistentStockDuringConcurrentIssues()
            throws Exception {

        int workerCount = 20;
        int issueQuantity = 2;

        ExecutorService executor = Executors.newFixedThreadPool(workerCount);

        CountDownLatch workersReady = new CountDownLatch(workerCount);

        CountDownLatch startSignal = new CountDownLatch(1);

        try {
            List<Future<Boolean>> results = new java.util.ArrayList<>();

            for (int i = 0; i < workerCount; i++) {
                results.add(executor.submit(() -> {
                    workersReady.countDown();

                    if (!startSignal.await(3, TimeUnit.SECONDS)) {
                        throw new AssertionError(
                                "Timed out waiting for start signal");
                    }

                    try {
                        inventoryService.issueStock(
                                "P001",
                                issueQuantity,
                                "U002",
                                "Concurrent issue");

                        return true;

                    } catch (IllegalArgumentException exception) {
                        return false;
                    }
                }));
            }

            assertTrue(
                    workersReady.await(3, TimeUnit.SECONDS),
                    "All workers should be ready");

            startSignal.countDown();

            int successfulIssues = 0;
            int rejectedIssues = 0;

            for (Future<Boolean> result : results) {
                if (result.get(5, TimeUnit.SECONDS)) {
                    successfulIssues++;
                } else {
                    rejectedIssues++;
                }
            }

            assertEquals(10, successfulIssues);
            assertEquals(10, rejectedIssues);

            assertEquals(
                    0,
                    inventoryService.findProductById("P001").getQuantity());

            assertEquals(
                    10,
                    inventoryService.getTransactionCount());

            assertEquals(
                    20,
                    inventoryService.getTransactionsForProduct("P001")
                            .stream()
                            .mapToInt(StockTransaction::getQuantity)
                            .sum());

        } finally {
            startSignal.countDown();
            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(5, TimeUnit.SECONDS),
                    "Executor should terminate");
        }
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
        InventoryService restoredService = createInventoryService();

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
        InventoryService restoredService = createInventoryService();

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
        InventoryService restoredService = createInventoryService();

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
        InventoryService restoredService = createInventoryService();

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
        InventoryService restoredService = createInventoryService();

        restoredService.addProduct(createProduct());

        assertThrows(
                IllegalStateException.class,
                () -> restoredService.restoreInventory(
                        List.of(),
                        List.of()));

        assertEquals(1, restoredService.getProductCount());
    }

    @Test
    void shouldAllowWarehouseManagerToReceiveStock() {
        StockReceipt receipt = inventoryService.receiveStock(
                "P001", 10, "MGR001", "Supplier delivery");

        assertEquals("MGR001", receipt.getPerformedByUserId());
        assertEquals(30, inventoryService.findProductById("P001").getQuantity());
    }

    @Test
    void shouldRejectWarehouseStaffReceivingStock() {
        assertThrows(
                IllegalArgumentException.class,
                () -> inventoryService.receiveStock(
                        "P001", 10, "U002", "Supplier delivery"));

        assertEquals(20, inventoryService.findProductById("P001").getQuantity());
        assertEquals(0, inventoryService.getTransactionCount());
    }

    @Test
    void shouldAllowWarehouseStaffToIssueStock() {
        StockIssue issue = inventoryService.issueStock(
                "P001", 5, "U002", "Department request");

        assertEquals("U002", issue.getPerformedByUserId());
        assertEquals(15, inventoryService.findProductById("P001").getQuantity());
    }

    @Test
    void shouldRejectUnknownUserPerformingStockOperation() {
        assertThrows(
                NoSuchElementException.class,
                () -> inventoryService.receiveStock(
                        "P001", 5, "UNKNOWN", "Delivery"));

        assertEquals(20, inventoryService.findProductById("P001").getQuantity());
        assertEquals(0, inventoryService.getTransactionCount());
    }

    @Test
    void shouldRejectInactiveUserPerformingStockOperation() {
        userService.updateUserStatus("U001", false);

        assertThrows(
                IllegalArgumentException.class,
                () -> inventoryService.receiveStock(
                        "P001", 5, "U001", "Delivery"));

        assertEquals(20, inventoryService.findProductById("P001").getQuantity());
        assertEquals(0, inventoryService.getTransactionCount());
    }

    @Test
    void shouldRejectInactiveStaffIssuingStock() {
        userService.updateUserStatus("U002", false);

        assertThrows(
                IllegalArgumentException.class,
                () -> inventoryService.issueStock(
                        "P001", 5, "U002", "Department request"));

        assertEquals(20, inventoryService.findProductById("P001").getQuantity());
        assertEquals(0, inventoryService.getTransactionCount());
    }

    @Test
    void shouldMaintainConsistentStockDuringConcurrentReceipts()
            throws Exception {

        int workerCount = 20;
        int receiptQuantity = 2;

        ExecutorService executor = Executors.newFixedThreadPool(workerCount);

        CountDownLatch workersReady = new CountDownLatch(workerCount);

        CountDownLatch startSignal = new CountDownLatch(1);

        try {
            List<Future<?>> results = new java.util.ArrayList<>();

            for (int i = 0; i < workerCount; i++) {
                results.add(executor.submit(() -> {
                    workersReady.countDown();

                    if (!startSignal.await(3, TimeUnit.SECONDS)) {
                        throw new AssertionError(
                                "Timed out waiting for start signal");
                    }

                    inventoryService.receiveStock(
                            "P001",
                            receiptQuantity,
                            "U001",
                            "Concurrent receipt");

                    return null;
                }));
            }

            assertTrue(
                    workersReady.await(3, TimeUnit.SECONDS),
                    "All workers should be ready");

            startSignal.countDown();

            for (Future<?> result : results) {
                result.get(5, TimeUnit.SECONDS);
            }

            assertEquals(
                    60,
                    inventoryService.findProductById("P001").getQuantity());

            assertEquals(
                    20,
                    inventoryService.getTransactionCount());

            assertEquals(
                    40,
                    inventoryService.getTransactionsForProduct("P001")
                            .stream()
                            .mapToInt(StockTransaction::getQuantity)
                            .sum());

        } finally {
            startSignal.countDown();
            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(5, TimeUnit.SECONDS),
                    "Executor should terminate");
        }
    }

    @Test
    void shouldMaintainConsistentStockDuringMixedConcurrentOperations()
            throws Exception {

        int workerCount = 20;

        inventoryService.receiveStock(
                "P001", 80, "U001", "Initial concurrency setup");

        ExecutorService executor = Executors.newFixedThreadPool(workerCount * 2);

        CountDownLatch workersReady = new CountDownLatch(workerCount * 2);

        CountDownLatch startSignal = new CountDownLatch(1);

        try {
            List<Future<?>> results = new java.util.ArrayList<>();

            for (int i = 0; i < workerCount; i++) {

                results.add(executor.submit(() -> {
                    workersReady.countDown();

                    if (!startSignal.await(3, TimeUnit.SECONDS)) {
                        throw new AssertionError(
                                "Timed out waiting for start signal");
                    }

                    inventoryService.receiveStock(
                            "P001", 5, "U001", "Concurrent receipt");

                    return null;
                }));

                results.add(executor.submit(() -> {
                    workersReady.countDown();

                    if (!startSignal.await(3, TimeUnit.SECONDS)) {
                        throw new AssertionError(
                                "Timed out waiting for start signal");
                    }

                    inventoryService.issueStock(
                            "P001", 2, "U002", "Concurrent issue");

                    return null;
                }));
            }

            assertTrue(
                    workersReady.await(3, TimeUnit.SECONDS),
                    "All workers should be ready");

            startSignal.countDown();

            for (Future<?> result : results) {
                result.get(5, TimeUnit.SECONDS);
            }

            assertEquals(
                    160,
                    inventoryService.findProductById("P001").getQuantity());

            assertEquals(
                    41,
                    inventoryService.getTransactionCount());

            int totalReceived = inventoryService
                    .getTransactionsForProduct("P001")
                    .stream()
                    .filter(StockReceipt.class::isInstance)
                    .mapToInt(StockTransaction::getQuantity)
                    .sum();

            int totalIssued = inventoryService
                    .getTransactionsForProduct("P001")
                    .stream()
                    .filter(StockIssue.class::isInstance)
                    .mapToInt(StockTransaction::getQuantity)
                    .sum();

            assertEquals(180, totalReceived);
            assertEquals(40, totalIssued);

        } finally {
            startSignal.countDown();
            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(5, TimeUnit.SECONDS),
                    "Executor should terminate");
        }
    }
}
