
package com.wms.persistence;

import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class UserRepository {

    private static final String FILE_NAME = "users.csv";

    private static final List<String> HEADER = List.of(
            "id",
            "name",
            "email",
            "role",
            "active"
    );

    private final FileManager fileManager;

    public UserRepository(FileManager fileManager) {
        this.fileManager = Objects.requireNonNull(
                fileManager,
                "FileManager cannot be null."
        );
    }

    /**
     * Saves all supplied users, replacing the existing CSV contents.
     */
    public void saveAll(List<User> users) throws IOException {
        Objects.requireNonNull(users, "Users cannot be null.");

        List<List<String>> records = new ArrayList<>();
        records.add(HEADER);

        Set<String> userIds = new HashSet<>();

        for (User user : users) {
            Objects.requireNonNull(user, "User list cannot contain null.");

            if (!userIds.add(user.getId())) {
                throw new IllegalArgumentException(
                        "Duplicate user ID: " + user.getId()
                );
            }

            String role = user.getRole();

            if (!isSupportedRole(role)) {
                throw new IllegalArgumentException(
                        "Unsupported user role: " + role
                );
            }

            records.add(List.of(
                    user.getId(),
                    user.getName(),
                    user.getEmail(),
                    role,
                    Boolean.toString(user.isActive())
            ));
        }

        fileManager.writeCsv(FILE_NAME, records);
    }

    /**
     * Loads users and reconstructs their original subclasses.
     */
    public List<User> findAll() throws IOException {
        List<List<String>> records =
                fileManager.readCsv(FILE_NAME);

        if (records.isEmpty()) {
            return List.of();
        }

        if (!records.get(0).equals(HEADER)) {
            throw new IllegalStateException(
                    "Invalid users.csv header. Expected: " + HEADER
            );
        }

        List<User> users = new ArrayList<>();
        Set<String> userIds = new HashSet<>();

        for (int i = 1; i < records.size(); i++) {
            List<String> row = records.get(i);

            int rowNumber = i + 1;

            if (row.size() != HEADER.size()) {
                throw invalidRow(
                        rowNumber,
                        "Expected " + HEADER.size()
                                + " columns but found " + row.size()
                );
            }

            try {
                String id = row.get(0);
                String name = row.get(1);
                String email = row.get(2);
                String role = row.get(3);
                boolean active = parseBoolean(row.get(4));

                if (!userIds.add(id)) {
                    throw new IllegalArgumentException(
                            "Duplicate user ID: " + id
                    );
                }

                User user = createUser(
                        id,
                        name,
                        email,
                        role
                );

                user.setActive(active);
                users.add(user);

            } catch (RuntimeException exception) {
                throw invalidRow(rowNumber, exception.getMessage());
            }
        }

        return List.copyOf(users);
    }

    private User createUser(
            String id,
            String name,
            String email,
            String role
    ) {
        return switch (role) {
            case "ADMIN" ->
                    new Admin(id, name, email);

            case "MANAGER" ->
                    new WarehouseManager(id, name, email);

            case "STAFF" ->
                    new WarehouseStaff(id, name, email);

            default -> throw new IllegalArgumentException(
                    "Unknown user role: " + role
            );
        };
    }

    private boolean isSupportedRole(String role) {
        return "ADMIN".equals(role)
                || "MANAGER".equals(role)
                || "STAFF".equals(role);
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
                "Invalid users.csv record at row "
                        + rowNumber + ": " + reason
        );
    }
}
