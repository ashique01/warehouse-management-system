
package com.wms.persistence;

import com.wms.model.user.Admin;
import com.wms.model.user.User;
import com.wms.model.user.WarehouseManager;
import com.wms.model.user.WarehouseStaff;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class UserRepositoryTest {

    @TempDir
    Path temporaryDirectory;

    private UserRepository repository;
    private FileManager fileManager;

    @BeforeEach
    void setUp() {
        fileManager = new FileManager(temporaryDirectory);
        repository = new UserRepository(fileManager);
    }

    @Test
    void shouldSaveAndLoadAllUserTypes() throws IOException {
        List<User> original = List.of(
                new Admin("U001", "Ashique", "ash@example.com"),
                new WarehouseManager(
                        "U002", "Bimohit", "bimohit@example.com"
                ),
                new WarehouseStaff(
                        "U003", "Pemba", "pemba@example.com"
                )
        );

        repository.saveAll(original);

        List<User> loaded = repository.findAll();

        assertEquals(3, loaded.size());

        assertInstanceOf(Admin.class, loaded.get(0));
        assertInstanceOf(WarehouseManager.class, loaded.get(1));
        assertInstanceOf(WarehouseStaff.class, loaded.get(2));

        assertEquals("U001", loaded.get(0).getId());
        assertEquals("U002", loaded.get(1).getId());
        assertEquals("U003", loaded.get(2).getId());
    }

    @Test
    void shouldPreserveAllUserProperties() throws IOException {
        Admin admin = new Admin(
                "U001",
                "Ashique Murad",
                "ash@example.com"
        );

        admin.setActive(false);

        repository.saveAll(List.of(admin));

        User loaded = repository.findAll().get(0);

        assertEquals(admin.getId(), loaded.getId());
        assertEquals(admin.getName(), loaded.getName());
        assertEquals(admin.getEmail(), loaded.getEmail());
        assertEquals(admin.getRole(), loaded.getRole());
        assertEquals(admin.isActive(), loaded.isActive());
    }

    @Test
    void shouldPreserveSpecialCharacters() throws IOException {
        WarehouseStaff staff = new WarehouseStaff(
                "U001",
                "Ashique, Murad",
                "ash@example.com"
        );

        repository.saveAll(List.of(staff));

        User loaded = repository.findAll().get(0);

        assertEquals("Ashique, Murad", loaded.getName());
    }

    @Test
    void shouldReturnEmptyListWhenFileDoesNotExist()
            throws IOException {

        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    void shouldReturnEmptyListWhenOnlyHeaderExists()
            throws IOException {

        repository.saveAll(List.of());

        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    void shouldReplaceExistingUserData()
            throws IOException {

        repository.saveAll(List.of(
                new Admin("U001", "Old Name", "old@example.com")
        ));

        repository.saveAll(List.of(
                new Admin("U002", "New Name", "new@example.com")
        ));

        List<User> loaded = repository.findAll();

        assertEquals(1, loaded.size());
        assertEquals("U002", loaded.get(0).getId());
    }

    @Test
    void shouldRejectDuplicateIdsBeforeWriting()
            throws IOException {

        repository.saveAll(List.of(
                new Admin("U001", "Original", "old@example.com")
        ));

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.saveAll(List.of(
                        new Admin("U002", "First", "first@example.com"),
                        new Admin("U002", "Second", "second@example.com")
                ))
        );

        assertEquals(
                "U001",
                repository.findAll().get(0).getId()
        );
    }

    @Test
    void shouldRejectInvalidHeader() throws IOException {
        Files.writeString(
                temporaryDirectory.resolve("users.csv"),
                "id,name,email,role\n"
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectUnknownRole() throws IOException {
        Files.writeString(
                temporaryDirectory.resolve("users.csv"),
                "id,name,email,role,active\n"
                        + "U001,Ashique,ash@example.com,UNKNOWN,true\n"
        );

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );

        assertTrue(exception.getMessage().contains("row 2"));
    }

    @Test
    void shouldRejectInvalidActiveStatus() throws IOException {
        Files.writeString(
                temporaryDirectory.resolve("users.csv"),
                "id,name,email,role,active\n"
                        + "U001,Ashique,ash@example.com,ADMIN,yes\n"
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectIncorrectColumnCount() throws IOException {
        Files.writeString(
                temporaryDirectory.resolve("users.csv"),
                "id,name,email,role,active\n"
                        + "U001,Ashique,ash@example.com,ADMIN\n"
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectDuplicateIdsWhenLoading() throws IOException {
        Files.writeString(
                temporaryDirectory.resolve("users.csv"),
                "id,name,email,role,active\n"
                        + "U001,Ashique,ash@example.com,ADMIN,true\n"
                        + "U001,Bimohit,bimohit@example.com,MANAGER,true\n"
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }

    @Test
    void shouldRejectInvalidEmailWhenLoading() throws IOException {
        Files.writeString(
                temporaryDirectory.resolve("users.csv"),
                "id,name,email,role,active\n"
                        + "U001,Ashique,invalid-email,ADMIN,true\n"
        );

        assertThrows(
                IllegalStateException.class,
                () -> repository.findAll()
        );
    }
}
