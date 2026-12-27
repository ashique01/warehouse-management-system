
package com.wms.persistence;

import com.wms.model.inventory.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProductRepositoryTest {

    @TempDir
    Path temporaryDirectory;

    private ProductRepository repository;

    @BeforeEach
    void setUp() {
        repository = new ProductRepository(
                new FileManager(temporaryDirectory)
        );
    }

    @Test
    void shouldSaveAndLoadProducts() throws IOException {
        List<Product> products = List.of(
                new Product(
                        "P001", "Laptop", "Electronics",
                        new BigDecimal("1200.00"), 25, 5
                ),
                new Product(
                        "P002", "Keyboard", "Accessories",
                        new BigDecimal("45.50"), 40, 10
                )
        );

        repository.saveAll(products);

        List<Product> loaded = repository.findAll();

        assertEquals(2, loaded.size());
        assertEquals("P001", loaded.get(0).getId());
        assertEquals("Laptop", loaded.get(0).getName());
        assertEquals(
                new BigDecimal("1200.00"),
                loaded.get(0).getUnitPrice()
        );
        assertEquals(25, loaded.get(0).getQuantity());
    }

    @Test
    void shouldPreserveInactiveStatus() throws IOException {
        Product product = new Product(
                "P001", "Laptop", "Electronics",
                new BigDecimal("1200.00"), 25, 5
        ).withActiveStatus(false);

        repository.saveAll(List.of(product));

        Product loaded = repository.findAll().get(0);

        assertFalse(loaded.isActive());
    }

    @Test
    void shouldPreserveSpecialCharacters() throws IOException {
        Product product = new Product(
                "P001",
                "Laptop, Model \"A\"",
                "Electronics",
                new BigDecimal("1200.00"),
                25,
                5
        );

        repository.saveAll(List.of(product));

        Product loaded = repository.findAll().get(0);

        assertEquals(product.getName(), loaded.getName());
    }

    @Test
    void shouldPreserveExactDecimalPrice() throws IOException {
        Product product = new Product(
                "P001", "Product", "Category",
                new BigDecimal("123456.789"),
                10, 2
        );

        repository.saveAll(List.of(product));

        assertEquals(
                new BigDecimal("123456.789"),
                repository.findAll().get(0).getUnitPrice()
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

        repository.saveAll(List.of(
                new Product(
                        "P001", "Original", "Category",
                        BigDecimal.TEN, 10, 2
                )
        ));

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.saveAll(List.of(
                        new Product(
                                "P002", "First", "Category",
                                BigDecimal.TEN, 10, 2
                        ),
                        new Product(
                                "P002", "Second", "Category",
                                BigDecimal.TEN, 10, 2
                        )
                ))
        );

        assertEquals(
                "P001",
                repository.findAll().get(0).getId()
        );
    }

    @Test
    void shouldRejectInvalidPriceWhenLoading() throws IOException {
        Files.writeString(
                temporaryDirectory.resolve("products.csv"),
                "id,name,category,unit_price,quantity,reorder_level,active\n"
                        + "P001,Laptop,Electronics,invalid,10,2,true\n"
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectInvalidQuantityWhenLoading() throws IOException {
        Files.writeString(
                temporaryDirectory.resolve("products.csv"),
                "id,name,category,unit_price,quantity,reorder_level,active\n"
                        + "P001,Laptop,Electronics,1200,-1,2,true\n"
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectInvalidActiveStatusWhenLoading()
            throws IOException {

        Files.writeString(
                temporaryDirectory.resolve("products.csv"),
                "id,name,category,unit_price,quantity,reorder_level,active\n"
                        + "P001,Laptop,Electronics,1200,10,2,yes\n"
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }
}
