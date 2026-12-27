package com.wms.service;

import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.ArrayList;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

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

        @Test
        void restoreUsersShouldLoadAllUsers() {
                UserService service = new UserService();

                List<User> restoredUsers = List.of(
                                new Admin("ADM001", "Administrator", "admin@test.com"),
                                new WarehouseManager(
                                                "MGR001", "Manager", "manager@test.com"),
                                new WarehouseStaff(
                                                "STF001", "Staff", "staff@test.com"));

                service.restoreUsers(restoredUsers);

                assertEquals(3, service.getUserCount());
                assertEquals("Administrator",
                                service.findById("ADM001").getName());
                assertEquals("Manager",
                                service.findById("MGR001").getName());
                assertEquals("Staff",
                                service.findById("STF001").getName());
        }

        @Test
        void restoreUsersShouldRejectDuplicateIds() {
                UserService service = new UserService();

                List<User> restoredUsers = List.of(
                                new Admin("ADM001", "Administrator", "admin@test.com"),
                                new WarehouseStaff(
                                                "ADM001", "Duplicate", "duplicate@test.com"));

                assertThrows(
                                IllegalArgumentException.class,
                                () -> service.restoreUsers(restoredUsers));

                assertEquals(0, service.getUserCount());
        }

        @Test
        void restoreUsersShouldRejectNonEmptyService() {
                UserService service = new UserService();

                service.addUser(
                                new Admin("ADM001", "Administrator", "admin@test.com"));

                assertThrows(
                                IllegalStateException.class,
                                () -> service.restoreUsers(List.of(
                                                new WarehouseStaff(
                                                                "STF001", "Staff", "staff@test.com"))));

                assertEquals(1, service.getUserCount());
        }

        @Test
        void shouldHandleConcurrentUserCreationAndReads() throws Exception {

                int threadCount = 8;
                int usersPerThread = 100;

                ExecutorService executor = Executors.newFixedThreadPool(threadCount);

                try {
                        List<Callable<Void>> tasks = new ArrayList<>();

                        for (int thread = 0; thread < threadCount; thread++) {

                                final int threadId = thread;

                                tasks.add(() -> {

                                        for (int i = 0; i < usersPerThread; i++) {

                                                String userId = String.format(
                                                                "T%02dU%03d",
                                                                threadId,
                                                                i);

                                                userService.addUser(
                                                                new WarehouseStaff(
                                                                                userId,
                                                                                "Concurrent User " + userId,
                                                                                userId.toLowerCase() + "@test.com"));

                                                // Exercise concurrent read operations.
                                                userService.getAllUsers();
                                                userService.searchByRole("STAFF");
                                                userService.getUserCount();
                                        }

                                        return null;
                                });
                        }

                        List<Future<Void>> results = executor.invokeAll(tasks);

                        // Propagate exceptions from worker threads.
                        for (Future<Void> result : results) {
                                result.get();
                        }

                        assertEquals(
                                        4 + (threadCount * usersPerThread),
                                        userService.getUserCount());

                        assertEquals(
                                        threadCount * usersPerThread,
                                        userService.searchByRole("STAFF").size() - 2);

                } finally {
                        executor.shutdownNow();
                }
        }

        @Test
        void shouldNotAllowModifyingUserReturnedByFindById() {
                User returned = userService.findById("STF001");

                returned.setName("Tampered Name");
                returned.setEmail("tampered@test.com");
                returned.setActive(false);

                User stored = userService.findById("STF001");

                assertEquals("Ashique Murad", stored.getName());
                assertEquals("ashique@test.com", stored.getEmail());
                assertTrue(stored.isActive());
        }

        @Test
        void shouldNotAllowModifyingUsersReturnedByGetAllUsers() {
                List<User> users = userService.getAllUsers();

                users.get(0).setName("Tampered Name");

                assertNotEquals(
                                "Tampered Name",
                                userService.findById(users.get(0).getId()).getName());
        }

        @Test
        void shouldNotAllowModifyingUsersReturnedBySearch() {
                User returned = userService.searchByRole("STAFF").get(0);

                String originalName = userService.findById(returned.getId()).getName();

                returned.setName("Tampered Name");

                assertEquals(
                                originalName,
                                userService.findById(returned.getId()).getName());
        }

        @Test
        void shouldNotAllowModifyingUserAfterAddingIt() {
                User original = new WarehouseStaff(
                                "STF999", "Original Name", "original@test.com");

                userService.addUser(original);

                original.setName("Tampered Name");

                assertEquals(
                                "Original Name",
                                userService.findById("STF999").getName());
        }

}
