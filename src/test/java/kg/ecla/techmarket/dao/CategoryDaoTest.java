package kg.ecla.techmarket.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.db.ConstraintViolationException;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.model.CategorySummary;
import kg.ecla.techmarket.model.Product;

class CategoryDaoTest {

    @TempDir Path tempDir;
    private CategoryDao dao;
    private ProductDao products;

    @BeforeEach
    void setUp() {
        Database database = new Database(tempDir.resolve("test.db"));
        database.initSchema();
        dao = new CategoryDao(database);
        products = new ProductDao(database);
    }

    private long insert(String name) {
        return dao.insert(new Category(0, name, null));
    }

    private long addProduct(String name, long categoryId) {
        return products.insert(new Product(0, name, categoryId, null, new BigDecimal("10.00"), 1, 5, "2026-12-25"));
    }

    private static List<String> names(List<CategorySummary> summaries) {
        return summaries.stream().map(s -> s.category().name()).toList();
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

    @Test
    void searchCountsProductsPerCategoryIncludingEmptyOnes() {
        long laptops = dao.insert(new Category(0, "Laptops", "Portable computers"));
        long phones = insert("Phones");
        insert("Наушники");
        addProduct("MacBook Air 13", laptops);
        addProduct("ThinkPad X1", laptops);
        addProduct("iPhone 16", phones);

        List<CategorySummary> all = dao.search("");
        assertEquals(List.of("Laptops", "Phones", "Наушники"), names(all));
        assertEquals(List.of(2, 1, 0), all.stream().map(CategorySummary::productCount).toList());
        assertEquals(new Category(laptops, "Laptops", "Portable computers"), all.get(0).category());
        assertEquals(all, dao.search(null));
    }

    @Test
    void searchIgnoresCaseInAnyAlphabetAndMatchesWildcardsLiterally() {
        insert("Ноутбуки");
        insert("Audio");
        insert("Sale 50%");
        insert("Cables_USB");
        assertEquals(List.of("Ноутбуки"), names(dao.search("НОУТ")));
        assertEquals(List.of("Ноутбуки"), names(dao.search("  буки ")));
        assertEquals(List.of("Audio"), names(dao.search("aUDIO")));
        assertEquals(List.of("Sale 50%"), names(dao.search("%")));
        assertEquals(List.of("Cables_USB"), names(dao.search("_")));
        assertTrue(dao.search("zzz").isEmpty());
    }

    @Test
    void findByIdUpdateAndCountProducts() {
        long id = insert("Laptops");
        assertEquals(new Category(id, "Laptops", null), dao.findById(id).orElseThrow());
        assertTrue(dao.findById(999).isEmpty());

        assertTrue(dao.update(new Category(id, "Notebooks", "Portable computers")));
        assertEquals(new Category(id, "Notebooks", "Portable computers"), dao.findById(id).orElseThrow());
        assertFalse(dao.update(new Category(999, "Ghost", null)));

        assertEquals(0, dao.countProducts(id));
        addProduct("MacBook Air 13", id);
        addProduct("ThinkPad X1", id);
        assertEquals(2, dao.countProducts(id));
        assertEquals("Notebooks", products.search("macbook", null).get(0).categoryName());
    }

    @Test
    void renamingToAnotherCategorysNameIsRejectedButChangingCaseOfItsOwnIsNot() {
        long laptops = insert("Laptops");
        long phones = insert("Phones");
        ConstraintViolationException e = assertThrows(ConstraintViolationException.class,
                () -> dao.update(new Category(phones, "LAPTOPS", null)));
        assertEquals(ConstraintViolationException.Type.UNIQUE, e.type());
        assertTrue(dao.update(new Category(laptops, "LAPTOPS", null)));
        assertEquals("LAPTOPS", dao.findById(laptops).orElseThrow().name());
    }

    @Test
    void deleteRemovesAnEmptyCategoryAndReportsAMissingOne() {
        long id = insert("Laptops");
        assertTrue(dao.delete(id));
        assertTrue(dao.findById(id).isEmpty());
        assertFalse(dao.delete(id));
    }

    @Test
    void foreignKeyProtectsCategoriesThatStillHoldProducts() {
        long laptops = insert("Laptops");
        long phones = insert("Phones");
        long macbook = addProduct("MacBook Air 13", laptops);

        ConstraintViolationException blocked = assertThrows(ConstraintViolationException.class,
                () -> dao.delete(laptops));
        assertEquals(ConstraintViolationException.Type.FOREIGN_KEY, blocked.type());
        assertTrue(dao.findById(laptops).isPresent());
        assertEquals("Laptops", products.findById(macbook).orElseThrow().categoryName());

        // A product cannot be moved to a category that does not exist either.
        Product product = products.findById(macbook).orElseThrow();
        ConstraintViolationException orphan = assertThrows(ConstraintViolationException.class,
                () -> products.update(withCategory(product, 999), product.quantity()));
        assertEquals(ConstraintViolationException.Type.FOREIGN_KEY, orphan.type());

        // Once the category is empty it can be deleted.
        assertTrue(products.update(withCategory(product, phones), product.quantity()));
        assertTrue(dao.delete(laptops));
        assertEquals("Phones", products.findById(macbook).orElseThrow().categoryName());
    }

    private static Product withCategory(Product p, long categoryId) {
        return new Product(p.id(), p.name(), categoryId, null, p.price(), p.quantity(), p.lowStockThreshold(),
                p.createdAt());
    }
}
