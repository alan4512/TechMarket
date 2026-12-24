package kg.ecla.techmarket.controller;

import static kg.ecla.techmarket.controller.FxTestSupport.onFx;
import static kg.ecla.techmarket.controller.FxTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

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

/** The "New category" dialog opened from the product form. */
class CategoryFormDialogTest {

    @TempDir Path tempDir;
    private CategoryService categories;

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
    }

    @BeforeEach
    void setUp() throws Exception {
        Database db = new Database(tempDir.resolve("categories.db"));
        db.initSchema();
        categories = new CategoryService(new CategoryDao(db));
        categories.create("Laptops", null);
    }

    private static Node node(CategoryFormDialog d, String id) {
        return d.dialog().getDialogPane().getContent().lookup(id);
    }

    private static void clickSave(CategoryFormDialog d) throws Exception {
        runFx(() -> ((Button) d.dialog().getDialogPane().lookupButton(FormDialog.SAVE)).fire());
    }

    @Test
    void validatesThenCreatesCategory() throws Exception {
        CategoryFormDialog d = onFx(() -> new CategoryFormDialog(null, categories));
        clickSave(d);
        assertEquals("Category name is required", onFx(() -> ((Label) node(d, "#nameError")).getText()));
        assertNull(onFx(() -> d.dialog().getResult()));

        runFx(() -> ((TextField) node(d, "#nameField")).setText("LAPTOPS"));
        clickSave(d);
        assertEquals("A category with this name already exists", onFx(() -> ((Label) node(d, "#nameError")).getText()));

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
}
