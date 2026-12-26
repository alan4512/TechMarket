package kg.ecla.techmarket.controller;

import static kg.ecla.techmarket.controller.FxTestSupport.onFx;
import static kg.ecla.techmarket.controller.FxTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.dao.CategoryDao;
import kg.ecla.techmarket.dao.OrderDao;
import kg.ecla.techmarket.dao.ProductDao;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.model.OrderItem;
import kg.ecla.techmarket.model.Product;
import kg.ecla.techmarket.model.ProductInput;
import kg.ecla.techmarket.model.StockStatus;
import kg.ecla.techmarket.service.CategoryService;
import kg.ecla.techmarket.service.ProductService;
import kg.ecla.techmarket.service.ValidationException;
import kg.ecla.techmarket.util.FormDialog;
import kg.ecla.techmarket.util.Language;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.PseudoLanguage;

/** The real product dialog (FXML, validation, Save button wiring) without showing a window. */
class ProductFormDialogTest {

    @TempDir Path tempDir;
    private ProductService products;
    private CategoryService categories;
    private Category laptops;

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
    }

    @BeforeEach
    void setUp() throws Exception {
        Database db = new Database(tempDir.resolve("form.db"));
        db.initSchema();
        products = new ProductService(new ProductDao(db));
        categories = new CategoryService(new CategoryDao(db));
        laptops = categories.create("Laptops", null);
        categories.create("Phones", null);
    }

    private ProductFormDialog open(Product existing) throws Exception {
        return onFx(() -> new ProductFormDialog(null, products, categories, existing));
    }

    @SuppressWarnings("unchecked")
    private static <T extends Node> T node(ProductFormDialog dialog, String id) {
        return (T) dialog.dialog().getDialogPane().getContent().lookup(id);
    }

    private static String text(ProductFormDialog dialog, String id) throws Exception {
        return onFx(() -> ((Label) node(dialog, id)).getText());
    }

    private static void clickSave(ProductFormDialog dialog) throws Exception {
        runFx(() -> ((Button) dialog.dialog().getDialogPane().lookupButton(FormDialog.SAVE)).fire());
    }

    private static String field(ProductFormDialog dialog, String id) throws Exception {
        return onFx(() -> ((TextField) node(dialog, id)).getText());
    }

    /** Another copy of the app, with its own connections, sells {@code quantity} of the product. */
    private void sellInAnotherCopy(Product product, int quantity) throws Exception {
        Database other = new Database(tempDir.resolve("form.db"));
        long customer;
        try (Connection c = other.getConnection(); PreparedStatement ps = c.prepareStatement(
                "INSERT INTO customers (name, created_at) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, "Aida");
            ps.setString(2, "2026-12-25");
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                assertTrue(keys.next());
                customer = keys.getLong(1);
            }
        }
        new OrderDao(other).create(customer,
                List.of(new OrderItem(product.id(), product.name(), quantity, product.price())), "2026-12-25");
    }

    private static void fill(ProductFormDialog d, String name, String category, String price, String qty, String min)
            throws Exception {
        runFx(() -> {
            ((TextField) node(d, "#nameField")).setText(name);
            ComboBox<Category> box = node(d, "#categoryBox");
            box.setValue(box.getItems().stream().filter(c -> c.name().equals(category)).findFirst().orElseThrow());
            ((TextField) node(d, "#priceField")).setText(price);
            ((TextField) node(d, "#quantityField")).setText(qty);
            ((TextField) node(d, "#minStockField")).setText(min);
        });
    }

    @Test
    void emptyFormShowsErrorsNextToFieldsAndStaysOpen() throws Exception {
        ProductFormDialog d = open(null);
        assertEquals("Add product", text(d, "#titleLabel"));
        assertEquals("5", onFx(() -> ((TextField) node(d, "#minStockField")).getText()), "default minimum stock");

        clickSave(d);
        assertNull(onFx(() -> d.dialog().getResult()), "dialog has no result, so it stays open");
        assertEquals("Product name is required", text(d, "#nameError"));
        assertEquals("Choose a category", text(d, "#categoryError"));
        assertEquals("Price is required", text(d, "#priceError"));
        assertEquals("Quantity is required", text(d, "#quantityError"));
        assertEquals("", text(d, "#minStockError"));
        assertTrue(onFx(() -> node(d, "#nameField").getStyleClass().contains("invalid")));
        assertTrue(products.search("", null).isEmpty(), "nothing was saved");
    }

    @Test
    void changingAFieldClearsOnlyItsError() throws Exception {
        ProductFormDialog d = open(null);
        clickSave(d);
        runFx(() -> ((TextField) node(d, "#nameField")).setText("M"));
        assertEquals("", text(d, "#nameError"));
        assertFalse(onFx(() -> node(d, "#nameField").getStyleClass().contains("invalid")));
        assertEquals("Price is required", text(d, "#priceError"));
    }

    @Test
    void invalidNumbersAreExplained() throws Exception {
        ProductFormDialog d = open(null);
        fill(d, "MacBook Air 13", "Laptops", "12.345", "-1", "two");
        clickSave(d);
        assertEquals("Price can have at most 2 decimal places", text(d, "#priceError"));
        assertEquals("Quantity cannot be negative", text(d, "#quantityError"));
        assertEquals("Minimum stock must be a whole number", text(d, "#minStockError"));
        assertNull(onFx(() -> d.dialog().getResult()));
    }

    @Test
    void validInputIsSavedAndReturned() throws Exception {
        ProductFormDialog d = open(null);
        fill(d, "MacBook Air 13", "Laptops", "1199,99", "3", "5");
        clickSave(d);
        Product saved = onFx(() -> d.dialog().getResult());
        assertNotNull(saved);
        assertEquals(new BigDecimal("1199.99"), saved.price());
        assertEquals("Laptops", saved.categoryName());
        assertEquals(1, products.search("macbook", null).size());
    }

    @Test
    void editPrefillsFieldsAndUpdatesTheSameProduct() throws Exception {
        Product existing = products.save(null, new ProductInput("ThinkPad X1", laptops.id(), "1499", "20", "5"));
        ProductFormDialog d = open(existing);
        assertEquals("Edit product", text(d, "#titleLabel"));
        assertEquals("ThinkPad X1", onFx(() -> ((TextField) node(d, "#nameField")).getText()));
        assertEquals("Laptops", onFx(() -> ((ComboBox<Category>) node(d, "#categoryBox")).getValue().name()));
        assertEquals("1499.00", onFx(() -> ((TextField) node(d, "#priceField")).getText()));
        assertEquals("20", onFx(() -> ((TextField) node(d, "#quantityField")).getText()));

        runFx(() -> ((TextField) node(d, "#quantityField")).setText("0"));
        clickSave(d);
        Product saved = onFx(() -> d.dialog().getResult());
        assertEquals(existing.id(), saved.id());
        assertEquals(StockStatus.OUT_OF_STOCK, saved.stockStatus());
        assertEquals(1, products.search("", null).size());
    }

    @Test
    void thePriceIsShownAndUnderstoodAsTheLanguageWritesIt() throws Exception {
        Product existing = products.save(null, new ProductInput("ThinkPad X1", laptops.id(), "1499.90", "20", "5"));
        try {
            Messages.use(Language.DE);
            ProductFormDialog empty = open(null);
            assertEquals("0,00", onFx(() -> ((TextField) node(empty, "#priceField")).getPromptText()));
            ProductFormDialog d = open(existing);
            assertEquals("1499,90", onFx(() -> ((TextField) node(d, "#priceField")).getText()));
            clickSave(d);
            assertEquals(existing.price(), onFx(() -> d.dialog().getResult()).price());
        } finally {
            PseudoLanguage.backToEnglish();
        }
    }

    @Test
    void anOrderMadeWhileTheFormIsOpenIsShownAndNotOverwritten() throws Exception {
        Product existing = products.save(null, new ProductInput("ThinkPad X1", laptops.id(), "1499", "20", "5"));
        ProductFormDialog d = open(existing);
        runFx(() -> ((TextField) node(d, "#priceField")).setText("1399"));
        sellInAnotherCopy(existing, 2);

        clickSave(d);
        assertNull(onFx(() -> d.dialog().getResult()), "the form stays open");
        assertEquals("The stock changed from 20 to 18 while this form was open, for example because of an order. "
                + "Nothing was saved. The quantity now shows the current stock; click Save again to save your "
                + "changes with it.", text(d, "#formError"));
        assertEquals("18", field(d, "#quantityField"), "the current stock");
        assertEquals("Changed from 20 to 18 meanwhile", text(d, "#quantityError"));
        assertEquals("1399", field(d, "#priceField"), "the other changes stay as entered");
        Product now = products.find(existing.id());
        assertEquals(18, now.quantity(), "the order's 2 were not put back");
        assertEquals(new BigDecimal("1499.00"), now.price(), "nothing was saved");

        clickSave(d);
        Product saved = onFx(() -> d.dialog().getResult());
        assertNotNull(saved, "saved, compared with the stock the form shows now");
        assertEquals(18, saved.quantity());
        assertEquals(new BigDecimal("1399.00"), saved.price());
    }

    @Test
    void aQuantityTypedWhileTheStockChangedIsReplacedByTheCurrentStockAndNamed() throws Exception {
        Product existing = products.save(null, new ProductInput("ThinkPad X1", laptops.id(), "1499", "20", "5"));
        ProductFormDialog d = open(existing);
        runFx(() -> ((TextField) node(d, "#quantityField")).setText("25"));
        sellInAnotherCopy(existing, 2);

        clickSave(d);
        assertEquals("The stock changed from 20 to 18 while this form was open, for example because of an order. "
                + "Nothing was saved. The quantity now shows the current stock instead of the 25 you entered; "
                + "check it and click Save again.", text(d, "#formError"));
        assertEquals("18", field(d, "#quantityField"));
        assertTrue(onFx(() -> node(d, "#quantityField").getStyleClass().contains("invalid")));
        assertEquals(18, products.find(existing.id()).quantity(), "25 was not written over the order");

        runFx(() -> ((TextField) node(d, "#quantityField")).setText("23"));
        assertEquals("", text(d, "#quantityError"), "typing clears the field's message");
        clickSave(d);
        assertEquals(23, onFx(() -> d.dialog().getResult()).quantity());
        assertEquals(23, products.find(existing.id()).quantity());
    }

    @Test
    void duplicateNameIsReportedOnTheNameField() throws Exception {
        products.save(null, new ProductInput("ThinkPad X1", laptops.id(), "1499", "20", "5"));
        ProductFormDialog d = open(null);
        fill(d, "thinkpad x1", "Laptops", "999", "1", "1");
        clickSave(d);
        assertEquals("A product with this name already exists", text(d, "#nameError"));
    }

    @Test
    void newCategoryButtonAddsAndSelectsTheCategory() throws Exception {
        ProductFormDialog d = open(null);
        runFx(() -> d.form().setCategoryCreator(() -> Optional.of(createCategory("Audio"))));
        runFx(() -> ((Button) node(d, "#newCategoryButton")).fire());
        ComboBox<Category> box = node(d, "#categoryBox");
        assertEquals("Audio", onFx(() -> box.getValue().name()));
        assertEquals(List.of("Audio", "Laptops", "Phones"),
                onFx(() -> box.getItems().stream().map(Category::name).toList()));
    }

    private Category createCategory(String name) {
        try {
            return categories.create(name, null);
        } catch (ValidationException e) {
            throw new IllegalStateException(e);
        }
    }
}
