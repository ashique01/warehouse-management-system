
package com.wms.service;

import com.wms.concurrent.ApplicationLock;
import com.wms.model.inventory.Product;
import com.wms.model.transaction.StockIssue;
import com.wms.model.transaction.StockReceipt;
import com.wms.model.transaction.StockTransaction;
import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;


import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class InventoryService {
    private final Map<String, Product> products = new HashMap<>();
    private final List<StockTransaction> transactions = new ArrayList<>();

    private final UserService userService;
    private final ApplicationLock applicationLock;

    public InventoryService(
            UserService userService,
            ApplicationLock applicationLock) {

        this.userService = Objects.requireNonNull(
                userService, "User service cannot be null.");

        this.applicationLock = Objects.requireNonNull(
                applicationLock, "Application lock cannot be null.");

        if (this.userService.getApplicationLock() != this.applicationLock) {
            throw new IllegalArgumentException(
                    "Inventory service and user service must share the same application lock.");
        }
    }

    ApplicationLock getApplicationLock() {
        return applicationLock;
    }

    // ---------- Product CRUD ----------

    public void addProduct(Product product) {
        applicationLock.write(() -> {
            if (product == null) {
                throw new IllegalArgumentException(
                        "Product cannot be null");
            }

            if (products.containsKey(product.getId())) {
                throw new IllegalArgumentException(
                        "Product already exists: " + product.getId());
            }

            products.put(product.getId(), product);
        });
    }

    public Product findProductById(String productId) {
        return applicationLock.read(() -> {
            requireText(productId, "Product ID");
            return products.get(productId.trim());
        });
    }

    public List<Product> getAllProducts() {
        return applicationLock.read(
                () -> List.copyOf(products.values()));
    }

    public List<Product> searchProductsByName(String name) {
        return applicationLock.read(() -> {
            requireText(name, "Search name");

            String searchTerm = name.trim().toLowerCase();

            return products.values().stream()
                    .filter(product -> product.getName()
                            .toLowerCase()
                            .contains(searchTerm))
                    .toList();
        });
    }

    public List<Product> searchProductsByCategory(String category) {
        return applicationLock.read(() -> {
            requireText(category, "Category");

            String searchTerm = category.trim();

            return products.values().stream()
                    .filter(product -> product.getCategory()
                            .equalsIgnoreCase(searchTerm))
                    .toList();
        });
    }

    public Product updateProduct(
            String productId,
            String name,
            String category,
            BigDecimal unitPrice,
            int reorderLevel) {
        return applicationLock.write(() -> {
            Product existing = requireProduct(productId);

            Product updated = existing.withDetails(
                    name, category, unitPrice, reorderLevel);

            products.put(existing.getId(), updated);

            return updated;
        });
    }

    public void updateProductStatus(String productId, boolean active) {
        applicationLock.write(() -> {
            Product existing = requireProduct(productId);

            products.put(
                    existing.getId(),
                    existing.withActiveStatus(active));
        });
    }

    public boolean deleteProduct(String productId) {
        return applicationLock.write(() -> {
            Product existing = requireProduct(productId);

            boolean hasTransactionHistory = transactions.stream()
                    .anyMatch(transaction -> transaction.getProductId()
                            .equals(existing.getId()));

            if (existing.getQuantity() > 0 || hasTransactionHistory) {
                return false;
            }

            products.remove(existing.getId());

            return true;
        });
    }

    public int getProductCount() {
        return applicationLock.read(products::size);
    }

    // ---------- Stock operations ----------

    public StockReceipt receiveStock(
            String productId,
            int quantity,
            String performedByUserId,
            String reference) {
        return applicationLock.write(() -> {
            requireStockReceiver(performedByUserId);

            Product product = requireActiveProduct(productId);
            validateQuantity(quantity);

            int updatedQuantity = Math.addExact(
                    product.getQuantity(), quantity);

            Product updatedProduct = product.withStockQuantity(updatedQuantity);

            StockReceipt receipt = new StockReceipt(
                    UUID.randomUUID().toString(),
                    product.getId(),
                    quantity,
                    Instant.now(),
                    performedByUserId,
                    reference);

            // Commit state only after validation and construction succeed.
            products.put(product.getId(), updatedProduct);
            transactions.add(receipt);

            return receipt;
        });
    }

    public StockIssue issueStock(
            String productId,
            int quantity,
            String performedByUserId,
            String reference) {
        return applicationLock.write(() -> {
            requireStockIssuer(performedByUserId);
            Product product = requireActiveProduct(productId);
            validateQuantity(quantity);

            if (quantity > product.getQuantity()) {
                throw new IllegalArgumentException(
                        "Insufficient stock. Available: "
                                + product.getQuantity());
            }

            int updatedQuantity = product.getQuantity() - quantity;

            Product updatedProduct = product.withStockQuantity(updatedQuantity);

            StockIssue issue = new StockIssue(
                    UUID.randomUUID().toString(),
                    product.getId(),
                    quantity,
                    Instant.now(),
                    performedByUserId,
                    reference);

            products.put(product.getId(), updatedProduct);
            transactions.add(issue);

            return issue;
        });
    }

    // ---------- Transaction history ----------

    public List<StockTransaction> getAllTransactions() {
        return applicationLock.read(
                () -> List.copyOf(transactions));
    }

    public List<StockTransaction> getTransactionsForProduct(
            String productId) {
        return applicationLock.read(() -> {
            requireText(productId, "Product ID");

            String id = productId.trim();

            return transactions.stream()
                    .filter(transaction -> transaction.getProductId().equals(id))
                    .toList();
        });
    }

    public int getTransactionCount() {
        return applicationLock.read(transactions::size);
    }

    // ---------- Restore persisted inventory ----------

    public void restoreInventory(
            Collection<Product> restoredProducts,
            Collection<StockTransaction> restoredTransactions) {
        applicationLock.write(() -> {
            Objects.requireNonNull(
                    restoredProducts,
                    "Restored products cannot be null.");

            Objects.requireNonNull(
                    restoredTransactions,
                    "Restored transactions cannot be null.");

            if (!products.isEmpty() || !transactions.isEmpty()) {
                throw new IllegalStateException(
                        "Inventory can only be restored into an empty service.");
            }

            Map<String, Product> productSnapshot = new HashMap<>();

            for (Product product : restoredProducts) {
                Objects.requireNonNull(
                        product,
                        "Restored products cannot contain null.");

                if (productSnapshot.putIfAbsent(
                        product.getId(), product) != null) {
                    throw new IllegalArgumentException(
                            "Duplicate product ID in restored data: "
                                    + product.getId());
                }
            }

            List<StockTransaction> transactionSnapshot = new ArrayList<>();

            Set<String> transactionIds = new HashSet<>();

            for (StockTransaction transaction : restoredTransactions) {
                Objects.requireNonNull(
                        transaction,
                        "Restored transactions cannot contain null.");

                if (!productSnapshot.containsKey(
                        transaction.getProductId())) {
                    throw new IllegalArgumentException(
                            "Transaction references unknown product: "
                                    + transaction.getProductId());
                }

                if (!transactionIds.add(
                        transaction.getTransactionId())) {
                    throw new IllegalArgumentException(
                            "Duplicate transaction ID in restored data: "
                                    + transaction.getTransactionId());
                }

                transactionSnapshot.add(transaction);
            }

            // Commit only after every record has passed validation.
            products.putAll(productSnapshot);
            transactions.addAll(transactionSnapshot);
        });
    }

    // ---------- Private validation helpers ----------

    private Product requireProduct(String productId) {
        requireText(productId, "Product ID");

        Product product = products.get(productId.trim());

        if (product == null) {
            throw new IllegalArgumentException(
                    "Product not found: " + productId);
        }

        return product;
    }

    private Product requireActiveProduct(String productId) {
        Product product = requireProduct(productId);

        if (!product.isActive()) {
            throw new IllegalArgumentException(
                    "Product is inactive: " + productId);
        }

        return product;
    }

    private void validateQuantity(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException(
                    "Quantity must be greater than zero");
        }
    }

    private void requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    fieldName + " cannot be empty");
        }
    }

    private void requireStockReceiver(String userId) {
        User user = userService.findById(userId);

        if (!user.isActive()) {
            throw new IllegalArgumentException(
                    "Inactive users cannot receive stock.");
        }

        if (!(user instanceof Admin || user instanceof WarehouseManager)) {
            throw new IllegalArgumentException(
                    "Only administrators and warehouse managers "
                            + "can receive stock.");
        }
    }

    private void requireStockIssuer(String userId) {
        User user = userService.findById(userId);

        if (!user.isActive()) {
            throw new IllegalArgumentException(
                    "Inactive users cannot issue stock.");
        }

        if (!(user instanceof Admin
                || user instanceof WarehouseManager
                || user instanceof WarehouseStaff)) {
            throw new IllegalArgumentException(
                    "This user role cannot issue stock.");
        }
    }

    boolean referencesUser(String userId) {
        return applicationLock.read(
                () -> transactions.stream().anyMatch(transaction -> transaction.getPerformedByUserId().equals(userId)));
    }
}
