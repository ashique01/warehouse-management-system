package com.wms;

import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UserModelTest {

    @Test
    void shouldCreateDifferentUserTypes() {
        User admin = new Admin("ADM001", "Admin", "admin@test.com");
        User manager = new WarehouseManager(
                "MGR001", "Manager", "manager@test.com");
        User staff = new WarehouseStaff(
                "STF001", "Staff", "staff@test.com");

        assertEquals("ADMIN", admin.getRole());
        assertEquals("MANAGER", manager.getRole());
        assertEquals("STAFF", staff.getRole());
    }

    @Test
    void shouldRejectEmptyUserName() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new Admin("ADM001", " ", "admin@test.com"));
    }

    @Test
    void shouldRejectInvalidEmail() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new Admin("ADM001", "Admin", "invalid-email"));
    }

    @Test
    void shouldAllowUpdatingUserDetails() {
        User staff = new WarehouseStaff(
                "STF001", "Original Name", "staff@test.com");

        staff.setName("Updated Name");

        assertEquals("Updated Name", staff.getName());
    }

    @Test
    void shouldCopyUserPreservingTypeAndActiveStatus() {
        User original = new WarehouseManager(
                "MGR001", "Manager", "manager@test.com");
        original.setActive(false);

        User copy = original.copy();

        assertInstanceOf(WarehouseManager.class, copy);
        assertEquals(original.getId(), copy.getId());
        assertEquals(original.getRole(), copy.getRole());
        assertFalse(copy.isActive());

        copy.setName("Changed Name");

        assertEquals("Manager", original.getName());
    }
}