
package com.wms.model.inventory;

import java.math.BigDecimal;
import java.util.Objects;

public final class Product {

    private final String id;
    private final String name;
    private final String category;
    private final BigDecimal unitPrice;
    private final int quantity;
    private final int reorderLevel;
    private final boolean active;

    public Product(
            String id,
            String name,
            String category,
            BigDecimal unitPrice,
            int quantity,
            int reorderLevel) {
        this.id = requireText(id, "Product ID");
        this.name = requireText(name, "Product name");
        this.category = requireText(category, "Product category");

        this.unitPrice = Objects.requireNonNull(
                unitPrice, "Unit price cannot be null");

        if (unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "Unit price cannot be negative");
        }

        if (quantity < 0) {
            throw new IllegalArgumentException(
                    "Quantity cannot be negative");
        }

        if (reorderLevel < 0) {
            throw new IllegalArgumentException(
                    "Reorder level cannot be negative");
        }

        this.quantity = quantity;
        this.reorderLevel = reorderLevel;
        this.active = true;
    }

    private Product(
            String id,
            String name,
            String category,
            BigDecimal unitPrice,
            int quantity,
            int reorderLevel,
            boolean active) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.reorderLevel = reorderLevel;
        this.active = active;
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    fieldName + " cannot be empty");
        }

        return value.trim();
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getCategory() {
        return category;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getReorderLevel() {
        return reorderLevel;
    }

    public boolean isActive() {
        return active;
    }

    public boolean isLowStock() {
        return quantity <= reorderLevel;
    }

    public Product withStockQuantity(int newQuantity) {
        if (newQuantity < 0) {
            throw new IllegalArgumentException(
                    "Quantity cannot be negative");
        }

        return new Product(
                id, name, category, unitPrice,
                newQuantity, reorderLevel, active);
    }

    public Product withDetails(
            String newName,
            String newCategory,
            BigDecimal newUnitPrice,
            int newReorderLevel) {
        String validatedName = requireText(newName, "Product name");
        String validatedCategory = requireText(
                newCategory, "Product category");

        Objects.requireNonNull(
                newUnitPrice, "Unit price cannot be null");

        if (newUnitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "Unit price cannot be negative");
        }

        if (newReorderLevel < 0) {
            throw new IllegalArgumentException(
                    "Reorder level cannot be negative");
        }

        return new Product(
                id, validatedName, validatedCategory,
                newUnitPrice, quantity, newReorderLevel, active);
    }

    public Product withActiveStatus(boolean newStatus) {
        return new Product(
                id, name, category, unitPrice,
                quantity, reorderLevel, newStatus);
    }

    @Override
    public String toString() {
        return "Product{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", category='" + category + '\'' +
                ", unitPrice=" + unitPrice +
                ", quantity=" + quantity +
                ", reorderLevel=" + reorderLevel +
                ", active=" + active +
                '}';
    }

    public static Product restore(
            String id,
            String name,
            String category,
            BigDecimal unitPrice,
            int quantity,
            int reorderLevel,
            boolean active) {
        Product product = new Product(
                id,
                name,
                category,
                unitPrice,
                quantity,
                reorderLevel);

        return product.withActiveStatus(active);
    }
}
