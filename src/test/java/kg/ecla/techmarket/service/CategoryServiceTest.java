package kg.ecla.techmarket.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.dao.CategoryDao;
import kg.ecla.techmarket.dao.ProductDao;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.model.CategorySummary;
import kg.ecla.techmarket.model.Product;
import kg.ecla.techmarket.util.Messages;

class CategoryServiceTest {

    @TempDir Path tempDir;
    private Database database;
    private CategoryService service;
    private ProductDao products;

    @BeforeEach
    void setUp() {
        database = new Database(tempDir.resolve("test.db"));
        database.initSchema();
        service = new CategoryService(new CategoryDao(database));
        products = new ProductDao(database);
    }

    private String nameError(String name) {
        return assertThrows(ValidationException.class, () -> service.create(name, null))
                .fieldErrors().get(CategoryService.NAME);
    }

    /** The general (not field-specific) message of the expected ValidationException. */
    private static String generalError(Executable action) {
        ValidationException e = assertThrows(ValidationException.class, action);
        assertTrue(e.fieldErrors().isEmpty());
        return e.getMessage();
    }

    private void addProduct(String name, long categoryId) {
        products.insert(new Product(0, name, categoryId, null, new BigDecimal("10.00"), 1, 5, "2026-12-25"));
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

    @Test
    void updateTrimsKeepsTheIdAndStoresEmptyDescriptionAsNull() throws ValidationException {
        Category original = service.create("Laptops", "Portable computers");
        Category updated = service.update(original.id(), "  Notebooks ", "  ");
        assertEquals(new Category(original.id(), "Notebooks", null), updated);
        assertEquals(List.of(updated), service.findAll());
    }

    @Test
    void updateMayChangeTheCaseOfItsOwnNameButNotTakeAnotherCategorysName() throws ValidationException {
        Category laptops = service.create("Ноутбуки", null);
        Category phones = service.create("Phones", null);
        assertEquals("НОУТБУКИ", service.update(laptops.id(), "НОУТБУКИ", null).name());
        ValidationException e = assertThrows(ValidationException.class,
                () -> service.update(phones.id(), "ноутбуки", null));
        assertEquals("A category with this name already exists", e.fieldErrors().get(CategoryService.NAME));
        assertEquals("Phones", service.findAll().get(0).name());
    }

    @Test
    void updateValidatesLikeCreate() throws ValidationException {
        Category c = service.create("Laptops", null);
        ValidationException e = assertThrows(ValidationException.class,
                () -> service.update(c.id(), " ", "x".repeat(201)));
        assertEquals("Category name is required", e.fieldErrors().get(CategoryService.NAME));
        assertEquals("Description must be at most 200 characters", e.fieldErrors().get(CategoryService.DESCRIPTION));
        assertEquals("Laptops", service.findAll().get(0).name());
    }

    @Test
    void updatingACategoryThatWasDeletedIsReported() throws ValidationException {
        Category c = service.create("Laptops", null);
        service.delete(c.id());
        assertEquals(Messages.get(CategoryService.NO_LONGER_EXISTS),
                generalError(() -> service.update(c.id(), "Notebooks", null)));
        assertTrue(service.findAll().isEmpty());
    }

    @Test
    void searchReturnsEachCategoryWithItsProductCount() throws ValidationException {
        Category laptops = service.create("Laptops", null);
        service.create("Phones", null);
        addProduct("MacBook Air 13", laptops.id());
        assertEquals(List.of(new CategorySummary(laptops, 1)), service.search("LAP"));
        assertEquals(List.of(1, 0), service.search(" ").stream().map(CategorySummary::productCount).toList());
    }

    @Test
    void emptyCategoryCanBeDeleted() throws ValidationException {
        Category c = service.create("Laptops", null);
        assertDoesNotThrow(() -> service.checkCanDelete(c.id()));
        service.delete(c.id());
        assertTrue(service.findAll().isEmpty());
    }

    @Test
    void categoryWithProductsCannotBeDeletedAndTheMessageSaysWhy() throws ValidationException {
        Category laptops = service.create("Laptops", null);
        addProduct("MacBook Air 13", laptops.id());
        String one = "\"Laptops\" cannot be deleted because it contains 1 product. "
                + "Move it to another category or delete it first.";
        assertEquals(one, generalError(() -> service.checkCanDelete(laptops.id())));
        assertEquals(one, generalError(() -> service.delete(laptops.id())));

        addProduct("ThinkPad X1", laptops.id());
        assertEquals("\"Laptops\" cannot be deleted because it contains 2 products. "
                + "Move them to another category or delete them first.",
                generalError(() -> service.delete(laptops.id())));
        assertEquals(List.of(laptops), service.findAll());
    }

    @Test
    void deletingACategoryThatNoLongerExistsIsReported() {
        assertEquals(Messages.get(CategoryService.NO_LONGER_EXISTS), generalError(() -> service.checkCanDelete(999)));
        assertEquals(Messages.get(CategoryService.NO_LONGER_EXISTS), generalError(() -> service.delete(999)));
    }

    @Test
    void foreignKeyStopsTheDeleteIfAProductAppearsAfterTheCheck() throws ValidationException {
        // The first count (the service's own check) misses the product, as if it was added a moment later;
        // the database's ON DELETE RESTRICT must still refuse, and the message uses the real count.
        CategoryDao racyDao = new CategoryDao(database) {
            private boolean firstCount = true;

            @Override
            public int countProducts(long categoryId) {
                if (firstCount) {
                    firstCount = false;
                    return 0;
                }
                return super.countProducts(categoryId);
            }
        };
        CategoryService racyService = new CategoryService(racyDao);
        Category laptops = racyService.create("Laptops", null);
        addProduct("MacBook Air 13", laptops.id());

        assertEquals(CategoryService.inUseMessage("Laptops", 1), generalError(() -> racyService.delete(laptops.id())));
        assertEquals(List.of(laptops), service.findAll());
    }
}
