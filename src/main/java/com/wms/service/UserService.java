package com.wms.service;

import com.wms.model.user.User;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Collection;

public class UserService {

    private final Map<String, User> users;

    public UserService() {
        this.users = new HashMap<>();
    }

    // CREATE
    public void addUser(User user) {
        Objects.requireNonNull(user, "User cannot be null.");

        String id = user.getId();

        if (users.containsKey(id)) {
            throw new IllegalArgumentException(
                    "A user with ID " + id + " already exists.");
        }

        users.put(id, user);
    }

    // READ: Find by ID
    public User findById(String id) {
        String validatedId = requireText(id, "User ID");

        User user = users.get(validatedId);

        if (user == null) {
            throw new NoSuchElementException(
                    "No user found with ID: " + validatedId);
        }

        return user;
    }

    // READ: Get all users
    public List<User> getAllUsers() {
        return List.copyOf(new ArrayList<>(users.values()));
    }

    // READ: Search by name
    public List<User> searchByName(String name) {
        String query = requireText(name, "Search name")
                .toLowerCase(Locale.ROOT);

        List<User> results = new ArrayList<>();

        for (User user : users.values()) {
            if (user.getName().toLowerCase(Locale.ROOT).contains(query)) {
                results.add(user);
            }
        }

        return List.copyOf(results);
    }

    // READ: Search by role
    public List<User> searchByRole(String role) {
        String query = requireText(role, "Role")
                .toUpperCase(Locale.ROOT);

        List<User> results = new ArrayList<>();

        for (User user : users.values()) {
            if (user.getRole().equalsIgnoreCase(query)) {
                results.add(user);
            }
        }

        return List.copyOf(results);
    }

    // UPDATE: Name and email
    public void updateUser(String id, String newName, String newEmail) {
        User user = findById(id);

        // Validate everything before changing the user.
        String validatedName = requireText(newName, "Name");
        String validatedEmail = requireText(newEmail, "Email");

        if (!validatedEmail.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Invalid email address.");
        }

        user.setName(validatedName);
        user.setEmail(validatedEmail);
    }

    // UPDATE: Active status
    public void updateUserStatus(String id, boolean active) {
        User user = findById(id);
        user.setActive(active);
    }

    // DELETE
    public void deleteUser(String id) {
        String validatedId = requireText(id, "User ID");

        User removed = users.remove(validatedId);

        if (removed == null) {
            throw new NoSuchElementException(
                    "Cannot delete. No user found with ID: " + validatedId);
        }
    }

    // RESTORE: Load persisted users during application startup.
    public synchronized void restoreUsers(Collection<User> restoredUsers) {
        Objects.requireNonNull(restoredUsers, "Restored users cannot be null.");

        if (!users.isEmpty()) {
            throw new IllegalStateException(
                    "Users can only be restored into an empty service.");
        }

        Map<String, User> restored = new HashMap<>();

        for (User user : restoredUsers) {
            Objects.requireNonNull(user, "Restored user cannot be null.");

            String id = user.getId();

            if (restored.putIfAbsent(id, user) != null) {
                throw new IllegalArgumentException(
                        "Duplicate user ID in restored data: " + id);
            }
        }

        users.putAll(restored);
    }

    public int getUserCount() {
        return users.size();
    }

    private String requireText(String value, String fieldName) {
        Objects.requireNonNull(value, fieldName + " cannot be null.");

        String trimmed = value.trim();

        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(
                    fieldName + " cannot be empty.");
        }

        return trimmed;
    }
}
