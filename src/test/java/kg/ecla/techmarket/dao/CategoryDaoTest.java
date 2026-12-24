package kg.ecla.techmarket.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.db.ConstraintViolationException;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Category;

class CategoryDaoTest {

    @TempDir Path tempDir;
    private CategoryDao dao;

    @BeforeEach
    void setUp() {
        Database database = new Database(tempDir.resolve("test.db"));
        database.initSchema();
        dao = new CategoryDao(database);
    }

    @Test
    void findAllIsSortedCaseInsensitively() {
        dao.insert(new Category(0, "phones", null));
        dao.insert(new Category(0, "Audio", "Headphones and speakers"));
        dao.insert(new Category(0, "Laptops", null));
        List<Category> all = dao.findAll();
        assertEquals(List.of("Audio", "Laptops", "phones"), all.stream().map(Category::name).toList());
        assertEquals("Headphones and speakers", all.get(0).description());
        assertNull(all.get(1).description());
    }

    @Test
    void duplicateNameIsRejectedByUniqueConstraint() {
        dao.insert(new Category(0, "Laptops", null));
        ConstraintViolationException e = assertThrows(ConstraintViolationException.class,
                () -> dao.insert(new Category(0, "LAPTOPS", null)));
        assertEquals(ConstraintViolationException.Type.UNIQUE, e.type());
    }

    @Test
    void existsByNameWorksForCyrillic() {
        long id = dao.insert(new Category(0, "Ноутбуки", null));
        assertTrue(dao.existsByName("НОУТБУКИ", 0));
        assertFalse(dao.existsByName("ноутбуки", id));
    }
}
