package kg.ecla.techmarket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.dao.CategoryDao;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Category;

class CategoryServiceTest {

    @TempDir Path tempDir;
    private CategoryService service;

    @BeforeEach
    void setUp() {
        Database database = new Database(tempDir.resolve("test.db"));
        database.initSchema();
        service = new CategoryService(new CategoryDao(database));
    }

    private String nameError(String name) {
        return assertThrows(ValidationException.class, () -> service.create(name, null))
                .fieldErrors().get(CategoryService.NAME);
    }

    @Test
    void createTrimsAndStoresEmptyDescriptionAsNull() throws ValidationException {
        Category c = service.create("  Laptops ", "   ");
        assertTrue(c.id() > 0);
        assertEquals("Laptops", c.name());
        assertNull(c.description());
        assertEquals(1, service.findAll().size());
    }

    @Test
    void nameRules() throws ValidationException {
        assertEquals("Category name is required", nameError("  "));
        assertEquals("Name must be at least 2 characters", nameError("A"));
        assertEquals("Name must be at most 50 characters", nameError("x".repeat(51)));
        service.create("Ноутбуки", null);
        assertEquals("A category with this name already exists", nameError("ноутбуки"));
    }

    @Test
    void descriptionLength() {
        ValidationException e = assertThrows(ValidationException.class,
                () -> service.create("Audio", "x".repeat(201)));
        assertEquals("Description must be at most 200 characters", e.fieldErrors().get(CategoryService.DESCRIPTION));
    }
}
