
package com.wms.service;

import com.wms.model.inventory.Product;
import com.wms.model.transaction.StockIssue;
import com.wms.model.transaction.StockReceipt;
import com.wms.model.transaction.StockTransaction;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.HashMap;
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

public class InventoryService {

    private final Map<String, Product> products = new HashMap<>();
    private final List<StockTransaction> transactions = new ArrayList<>();

    // ---------- Product CRUD ----------

    public synchronized void addProduct(Product product) {
        if (product == null) {
            throw new IllegalArgumentException(
                    "Product cannot be null");
        }

        if (products.containsKey(product.getId())) {
            throw new IllegalArgumentException(
                    "Product already exists: " + product.getId());
        }

        products.put(product.getId(), product);
    }

    public synchronized Product findProductById(String productId) {
        requireText(productId, "Product ID");

        return products.get(productId.trim());
    }

    public synchronized List<Product> getAllProducts() {
        return List.copyOf(products.values());
    }

    public synchronized List<Product> searchProductsByName(String name) {
        requireText(name, "Search name");

        String searchTerm = name.trim().toLowerCase();

        return products.values().stream()
                .filter(product -> product.getName()
                        .toLowerCase()
                        .contains(searchTerm))
                .toList();
    }

    public synchronized List<Product> searchProductsByCategory(
            String category) {
        requireText(category, "Category");

        String searchTerm = category.trim().toLowerCase();

        return products.values().stream()
                .filter(product -> product.getCategory()
                        .equalsIgnoreCase(searchTerm))
                .toList();
    }

    public synchronized Product updateProduct(
            String productId,
            String name,
            String category,
            java.math.BigDecimal unitPrice,
            int reorderLevel) {
        Product existing = requireProduct(productId);

        Product updated = existing.withDetails(
                name, category, unitPrice, reorderLevel);

        products.put(productId.trim(), updated);

        return updated;
    }

    public synchronized void updateProductStatus(
            String productId,
            boolean active) {
        Product existing = requireProduct(productId);

        products.put(
                productId.trim(),
                existing.withActiveStatus(active));
    }

    public synchronized boolean deleteProduct(String productId) {
        Product existing = requireProduct(productId);

        boolean hasTransactionHistory = transactions.stream()
                .anyMatch(transaction -> transaction.getProductId()
                        .equals(existing.getId()));

        if (existing.getQuantity() > 0 || hasTransactionHistory) {
            return false;
        }

        products.remove(existing.getId());

        return true;
    }

    public synchronized int getProductCount() {
        return products.size();
    }

    // ---------- Stock operations ----------

    public synchronized StockReceipt receiveStock(
            String productId,
            int quantity,
            String performedByUserId,
            String reference) {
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

        // Commit state only after all validation and construction succeeds.
        products.put(product.getId(), updatedProduct);
        transactions.add(receipt);

        return receipt;
    }

    public synchronized StockIssue issueStock(
            String productId,
            int quantity,
            String performedByUserId,
            String reference) {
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
    }

    // ---------- Transaction history ----------

    public synchronized List<StockTransaction> getAllTransactions() {
        return List.copyOf(transactions);
    }

    public synchronized List<StockTransaction> getTransactionsForProduct(
            String productId) {
        requireText(productId, "Product ID");

        String id = productId.trim();

        return transactions.stream()
                .filter(transaction -> transaction.getProductId().equals(id))
                .toList();
    }

    public synchronized int getTransactionCount() {
        return transactions.size();
    }

    // RESTORE: Load persisted inventory during application startup.
    public synchronized void restoreInventory(
            Collection<Product> restoredProducts,
            Collection<StockTransaction> restoredTransactions) {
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

            if (!productSnapshot.containsKey(transaction.getProductId())) {
                throw new IllegalArgumentException(
                        "Transaction references unknown product: "
                                + transaction.getProductId());
            }

            if (!transactionIds.add(transaction.getTransactionId())) {
                throw new IllegalArgumentException(
                        "Duplicate transaction ID in restored data: "
                                + transaction.getTransactionId());
            }

            transactionSnapshot.add(transaction);
        }

        // Commit only after every record has passed validation.
        products.putAll(productSnapshot);
        transactions.addAll(transactionSnapshot);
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
}
