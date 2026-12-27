
package com.wms.persistence;

import com.wms.model.inventory.Product;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class ProductRepository {

    private static final String FILE_NAME = "products.csv";

    private static final List<String> HEADER = List.of(
            "id",
            "name",
            "category",
            "unit_price",
            "quantity",
            "reorder_level",
            "active"
    );

    private final FileManager fileManager;

    public ProductRepository(FileManager fileManager) {
        this.fileManager = Objects.requireNonNull(
                fileManager,
                "FileManager cannot be null."
        );
    }

    public void saveAll(List<Product> products) throws IOException {
        Objects.requireNonNull(products, "Products cannot be null.");

        List<List<String>> records = new ArrayList<>();
        records.add(HEADER);

        Set<String> productIds = new HashSet<>();

        for (Product product : products) {
            Objects.requireNonNull(
                    product,
                    "Product list cannot contain null."
            );

            if (!productIds.add(product.getId())) {
                throw new IllegalArgumentException(
                        "Duplicate product ID: " + product.getId()
                );
            }

            records.add(List.of(
                    product.getId(),
                    product.getName(),
                    product.getCategory(),
                    product.getUnitPrice().toPlainString(),
                    Integer.toString(product.getQuantity()),
                    Integer.toString(product.getReorderLevel()),
                    Boolean.toString(product.isActive())
            ));
        }

        fileManager.writeCsv(FILE_NAME, records);
    }

    public List<Product> findAll() throws IOException {
        List<List<String>> records =
                fileManager.readCsv(FILE_NAME);

        if (records.isEmpty()) {
            return List.of();
        }

        if (!records.get(0).equals(HEADER)) {
            throw new IllegalStateException(
                    "Invalid products.csv header. Expected: " + HEADER
            );
        }

        List<Product> products = new ArrayList<>();
        Set<String> productIds = new HashSet<>();

        for (int i = 1; i < records.size(); i++) {
            List<String> row = records.get(i);
            int rowNumber = i + 1;

            try {
                if (row.size() != HEADER.size()) {
                    throw new IllegalArgumentException(
                            "Expected " + HEADER.size()
                                    + " columns but found " + row.size()
                    );
                }

                String id = row.get(0);

                if (!productIds.add(id)) {
                    throw new IllegalArgumentException(
                            "Duplicate product ID: " + id
                    );
                }

                Product product = Product.restore(
                        id,
                        row.get(1),
                        row.get(2),
                        new BigDecimal(row.get(3)),
                        Integer.parseInt(row.get(4)),
                        Integer.parseInt(row.get(5)),
                        parseBoolean(row.get(6))
                );

                products.add(product);

            } catch (RuntimeException exception) {
                throw invalidRow(rowNumber, exception.getMessage());
            }
        }

        return List.copyOf(products);
    }

    private boolean parseBoolean(String value) {
        if ("true".equalsIgnoreCase(value)) {
            return true;
        }

        if ("false".equalsIgnoreCase(value)) {
            return false;
        }

        throw new IllegalArgumentException(
                "Invalid active status: " + value
        );
    }

    private IllegalStateException invalidRow(
            int rowNumber,
            String reason
    ) {
        return new IllegalStateException(
                "Invalid products.csv record at row "
                        + rowNumber + ": " + reason
        );
    }
}
