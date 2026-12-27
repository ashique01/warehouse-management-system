package com.wms.model.user;

import java.util.Objects;

public abstract class User {

    private final String id;
    private String name;
    private String email;
    private boolean active;

    protected User(String id, String name, String email) {
        this.id = requireText(id, "User ID");
        setName(name);
        setEmail(email);
        this.active = true;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = requireText(name, "Name");
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        String value = requireText(email, "Email");

        if (!value.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Invalid email address.");
        }

        this.email = value;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public abstract String getRole();

    protected static String requireText(String value, String fieldName) {
        Objects.requireNonNull(value, fieldName + " cannot be null.");

        String trimmed = value.trim();

        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " cannot be empty.");
        }

        return trimmed;
    }

    @Override
    public String toString() {
        return "User{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", email='" + email + '\'' +
                ", role='" + getRole() + '\'' +
                ", active=" + active +
                '}';
    }
}