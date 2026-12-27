package com.wms.service;

import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

class UserServiceTest {

        private UserService userService;

        @BeforeEach
        void setUp() {
                userService = new UserService();

                userService.addUser(
                                new Admin("ADM001", "System Admin", "admin@test.com"));

                userService.addUser(
                                new WarehouseManager(
                                                "MGR001", "John Manager", "manager@test.com"));

                userService.addUser(
                                new WarehouseStaff(
                                                "STF001", "Ashique Murad", "ashique@test.com"));

                userService.addUser(
                                new WarehouseStaff(
                                                "STF002", "David Staff", "david@test.com"));
        }

        @Test
        void shouldAddUser() {
                userService.addUser(
                                new WarehouseStaff(
                                                "STF003", "New Staff", "new@test.com"));

                assertEquals(5, userService.getUserCount());
        }

        @Test
        void shouldRejectDuplicateUserId() {
                User duplicate = new WarehouseStaff(
                                "STF001", "Another Staff", "another@test.com");

                assertThrows(
                                IllegalArgumentException.class,
                                () -> userService.addUser(duplicate));

                assertEquals(4, userService.getUserCount());
        }

        @Test
        void shouldFindUserById() {
                User user = userService.findById("STF001");

                assertEquals("Ashique Murad", user.getName());
        }

        @Test
        void shouldThrowWhenUserDoesNotExist() {
                assertThrows(
                                NoSuchElementException.class,
                                () -> userService.findById("UNKNOWN"));
        }

        @Test
        void shouldReturnAllUsers() {
                List<User> users = userService.getAllUsers();

                assertEquals(4, users.size());
        }

        @Test
        void shouldSearchUsersByNameIgnoringCase() {
                List<User> results = userService.searchByName("ashique");

                assertEquals(1, results.size());
                assertEquals("STF001", results.get(0).getId());
        }

        @Test
        void shouldSearchUsersByRole() {
                List<User> results = userService.searchByRole("staff");

                assertEquals(2, results.size());
        }

        @Test
        void shouldUpdateUserDetails() {
                userService.updateUser(
                                "STF001",
                                "Updated Name",
                                "updated@test.com");

                User updated = userService.findById("STF001");

                assertEquals("Updated Name", updated.getName());
                assertEquals("updated@test.com", updated.getEmail());
        }

        @Test
        void shouldUpdateUserStatus() {
                userService.updateUserStatus("STF001", false);

                assertFalse(userService.findById("STF001").isActive());
        }

        @Test
        void shouldDeleteUser() {
                userService.deleteUser("STF001");

                assertEquals(3, userService.getUserCount());

                assertThrows(
                                NoSuchElementException.class,
                                () -> userService.findById("STF001"));
        }

        @Test
        void shouldRejectDeletingUnknownUser() {
                assertThrows(
                                NoSuchElementException.class,
                                () -> userService.deleteUser("UNKNOWN"));
        }

        @Test
        void shouldNotAllowModifyingReturnedList() {
                List<User> users = userService.getAllUsers();

                assertThrows(
                                UnsupportedOperationException.class,
                                () -> users.clear());

                assertEquals(4, userService.getUserCount());
        }

        @Test
        void shouldNotPartiallyUpdateUserWhenEmailIsInvalid() {
                User original = userService.findById("STF001");

                assertThrows(
                                IllegalArgumentException.class,
                                () -> userService.updateUser(
                                                "STF001",
                                                "Changed Name",
                                                "invalid-email"));

                User unchanged = userService.findById("STF001");

                assertEquals(original.getName(), unchanged.getName());
                assertEquals(original.getEmail(), unchanged.getEmail());
        }
}
