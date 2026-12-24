package kg.ecla.techmarket.controller;

import static kg.ecla.techmarket.controller.FxTestSupport.onFx;
import static kg.ecla.techmarket.controller.FxTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.dao.CategoryDao;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.service.CategoryService;
import kg.ecla.techmarket.util.FormDialog;

/** The "New category" dialog (Categories page and product form) and the "Edit category" dialog. */
class CategoryFormDialogTest {

    @TempDir Path tempDir;
    private CategoryService categories;
    private Category laptops;

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
    }

    @BeforeEach
    void setUp() throws Exception {
        Database db = new Database(tempDir.resolve("categories.db"));
        db.initSchema();
        categories = new CategoryService(new CategoryDao(db));
        laptops = categories.create("Laptops", null);
    }

    private static Node node(CategoryFormDialog d, String id) {
        return d.dialog().getDialogPane().getContent().lookup(id);
    }

    private static String text(CategoryFormDialog d, String id) throws Exception {
        return onFx(() -> switch (node(d, id)) {
            case Label label -> label.getText();
            case TextField field -> field.getText();
            case TextArea area -> area.getText();
            default -> throw new AssertionError(id + " has no text");
        });
    }

    private static void clickSave(CategoryFormDialog d) throws Exception {
        runFx(() -> ((Button) d.dialog().getDialogPane().lookupButton(FormDialog.SAVE)).fire());
    }

    private List<String> names() {
        return categories.findAll().stream().map(Category::name).toList();
    }

    @Test
    void validatesThenCreatesCategory() throws Exception {
        CategoryFormDialog d = onFx(() -> new CategoryFormDialog(null, categories, null));
        assertEquals("New category", onFx(() -> d.dialog().getTitle()));
        assertEquals("New category", text(d, "#titleLabel"));
        clickSave(d);
        assertEquals("Category name is required", text(d, "#nameError"));
        assertNull(onFx(() -> d.dialog().getResult()));

        runFx(() -> ((TextField) node(d, "#nameField")).setText("LAPTOPS"));
        clickSave(d);
        assertEquals("A category with this name already exists", text(d, "#nameError"));

        runFx(() -> {
            ((TextField) node(d, "#nameField")).setText("Audio");
            ((TextArea) node(d, "#descriptionField")).setText("Headphones and speakers");
        });
        clickSave(d);
        Category created = onFx(() -> d.dialog().getResult());
        assertTrue(created.id() > 0);
        assertEquals("Audio", created.name());
        assertEquals("Headphones and speakers", created.description());
        assertEquals(2, categories.findAll().size());
    }

    @Test
    void editPrefillsTheFormAndUpdatesTheSameCategory() throws Exception {
        Category phones = categories.create("Phones", "Smartphones");
        CategoryFormDialog d = onFx(() -> new CategoryFormDialog(null, categories, phones));
        assertEquals("Edit category", onFx(() -> d.dialog().getTitle()));
        assertEquals("Edit category", text(d, "#titleLabel"));
        assertEquals("Phones", text(d, "#nameField"));
        assertEquals("Smartphones", text(d, "#descriptionField"));
        assertEquals("", text(d, "#nameError"), "no errors before the first save");

        runFx(() -> ((TextField) node(d, "#nameField")).setText("laptops"));
        clickSave(d);
        assertEquals("A category with this name already exists", text(d, "#nameError"));
        assertNull(onFx(() -> d.dialog().getResult()));

        runFx(() -> {
            ((TextField) node(d, "#nameField")).setText("  Mobile phones ");
            ((TextArea) node(d, "#descriptionField")).setText("   ");
        });
        clickSave(d);
        assertEquals(new Category(phones.id(), "Mobile phones", null), onFx(() -> d.dialog().getResult()));
        assertEquals(List.of("Laptops", "Mobile phones"), names());
    }

    @Test
    void editingACategoryWithoutDescriptionShowsAnEmptyField() throws Exception {
        CategoryFormDialog d = onFx(() -> new CategoryFormDialog(null, categories, laptops));
        assertEquals("Laptops", text(d, "#nameField"));
        assertEquals("", text(d, "#descriptionField"));
        clickSave(d);
        assertEquals(laptops, onFx(() -> d.dialog().getResult()), "saving unchanged values keeps the category");
    }
}
