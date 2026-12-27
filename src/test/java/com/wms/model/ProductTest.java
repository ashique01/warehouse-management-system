
package com.wms.model;

import com.wms.model.inventory.Product;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class ProductTest {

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
    void shouldCreateProduct() {
        Product product = createProduct();

        assertEquals("P001", product.getId());
        assertEquals("Keyboard", product.getName());
        assertEquals(20, product.getQuantity());
        assertEquals(new BigDecimal("49.99"), product.getUnitPrice());
        assertTrue(product.isActive());
    }

    @Test
    void shouldRejectBlankProductId() {
        assertThrows(IllegalArgumentException.class, () ->
                new Product(
                        " ", "Keyboard", "Electronics",
                        new BigDecimal("49.99"), 20, 5
                )
        );
    }

    @Test
    void shouldRejectNegativePrice() {
        assertThrows(IllegalArgumentException.class, () ->
                new Product(
                        "P001", "Keyboard", "Electronics",
                        new BigDecimal("-1.00"), 20, 5
                )
        );
    }

    @Test
    void shouldRejectNegativeQuantity() {
        assertThrows(IllegalArgumentException.class, () ->
                new Product(
                        "P001", "Keyboard", "Electronics",
                        new BigDecimal("49.99"), -1, 5
                )
        );
    }

    @Test
    void shouldRejectNegativeReorderLevel() {
        assertThrows(IllegalArgumentException.class, () ->
                new Product(
                        "P001", "Keyboard", "Electronics",
                        new BigDecimal("49.99"), 20, -1
                )
        );
    }

    @Test
    void shouldIdentifyLowStock() {
        Product product = createProduct().withStockQuantity(5);

        assertTrue(product.isLowStock());
    }

    @Test
    void shouldReturnUpdatedProductWithoutChangingOriginal() {
        Product original = createProduct();
        Product updated = original.withStockQuantity(30);

        assertEquals(20, original.getQuantity());
        assertEquals(30, updated.getQuantity());
        assertEquals(original.getId(), updated.getId());
    }

    @Test
    void shouldRejectNegativeUpdatedQuantity() {
        Product product = createProduct();

        assertThrows(
                IllegalArgumentException.class,
                () -> product.withStockQuantity(-1)
        );
    }

    @Test
    void shouldUpdateProductDetailsWithoutChangingStock() {
        Product original = createProduct();

        Product updated = original.withDetails(
                "Mechanical Keyboard",
                "Computer Accessories",
                new BigDecimal("79.99"),
                10
        );

        assertEquals("Mechanical Keyboard", updated.getName());
        assertEquals("Computer Accessories", updated.getCategory());
        assertEquals(new BigDecimal("79.99"), updated.getUnitPrice());
        assertEquals(10, updated.getReorderLevel());
        assertEquals(20, updated.getQuantity());
    }
}
