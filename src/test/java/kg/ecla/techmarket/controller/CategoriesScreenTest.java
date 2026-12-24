package kg.ecla.techmarket.controller;

import static kg.ecla.techmarket.controller.FxTestSupport.onFx;
import static kg.ecla.techmarket.controller.FxTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;

import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.model.CategorySummary;
import kg.ecla.techmarket.model.Product;
import kg.ecla.techmarket.model.ProductInput;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.CategoryService;
import kg.ecla.techmarket.service.ProductService;
import kg.ecla.techmarket.util.Navigator;

/**
 * Drives the real Categories page (FXML + controller + services + SQLite) on the JavaFX thread.
 * Modal dialogs are replaced by {@link FakeDialogs}; the form itself is tested in CategoryFormDialogTest.
 */
class CategoriesScreenTest {

    private static final String MUTED = "cell-muted";

    @TempDir Path tempDir;
    private Parent page;
    private CategoriesController controller;
    private CategoryService categories;
    private ProductService products;
    private Category laptops;
    private Category phones;
    private Category headphones;
    private final FakeDialogs dialogs = new FakeDialogs();

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
    }

    @BeforeEach
    void setUp() throws Exception {
        AppContext.initialize(new Database(tempDir.resolve("categories.db")));
        categories = AppContext.categories();
        products = AppContext.products();
        laptops = categories.create("Laptops", "Portable computers");
        phones = categories.create("Phones", null);
        headphones = categories.create("Наушники", "Wireless\nand wired");
        products.save(null, new ProductInput("MacBook Air 13", laptops.id(), "1199.99", "3", "5"));
        products.save(null, new ProductInput("ThinkPad X1", laptops.id(), "1499", "20", "5"));
        products.save(null, new ProductInput("iPhone 16", phones.id(), "899", "0", "5"));
        FXMLLoader loader = Navigator.loader("categories.fxml");
        page = onFx(() -> Navigator.load(loader));
        controller = loader.getController();
        controller.setDialogs(dialogs);
    }

    @SuppressWarnings("unchecked")
    private TableView<CategorySummary> table() {
        return (TableView<CategorySummary>) page.lookup("#categoryTable");
    }

    private List<String> rowNames() throws Exception {
        return onFx(() -> table().getItems().stream().map(s -> s.category().name()).toList());
    }

    private List<Integer> rowCounts() throws Exception {
        return onFx(() -> table().getItems().stream().map(CategorySummary::productCount).toList());
    }

    private CategorySummary row(String name) throws Exception {
        return onFx(() -> findRow(name));
    }

    private CategorySummary findRow(String name) {
        return table().getItems().stream().filter(s -> s.category().name().equals(name)).findFirst().orElseThrow();
    }

    private String selectedName() throws Exception {
        return onFx(() -> table().getSelectionModel().getSelectedItem().category().name());
    }

    private String text(String id) throws Exception {
        return onFx(() -> ((Label) page.lookup(id)).getText());
    }

    private String placeholder() throws Exception {
        return onFx(() -> ((Label) table().getPlaceholder()).getText());
    }

    private void search(String text) throws Exception {
        runFx(() -> ((TextField) page.lookup("#searchField")).setText(text));
    }

    /** Makes the page read the database again, the way typing in the search field does. */
    private void refresh() throws Exception {
        search("x");
        search("");
    }

    private void sortBy(String columnHeader, TableColumn.SortType direction) throws Exception {
        runFx(() -> {
            TableColumn<CategorySummary, ?> column = table().getColumns().stream()
                    .filter(c -> c.getText().equals(columnHeader)).findFirst().orElseThrow();
            column.setSortType(direction);
            table().getSortOrder().setAll(List.of(column));
        });
    }

    private boolean muted(String columnHeader, String categoryName) throws Exception {
        return onFx(() -> cell(columnHeader, categoryName).getStyleClass().contains(MUTED));
    }

    /** Table cells only exist after CSS and layout, so attach the page to a (never shown) scene. */
    private void layOut() throws Exception {
        runFx(() -> {
            if (page.getScene() == null) {
                new Scene(page, 1240, 780);
            }
            page.applyCss();
            page.layout();
        });
    }

    @Test
    void tableShowsEveryCategoryWithItsProductCount() throws Exception {
        assertEquals(List.of("Laptops", "Phones", "Наушники"), rowNames());
        assertEquals(List.of(2, 1, 0), rowCounts());
        assertEquals("3 categories", text("#countLabel"));
        assertFalse(onFx(() -> page.lookup("#clearSearchLink").isVisible()));
        assertEquals("", text("#statusLabel"));
    }

    @Test
    void sortingByProductsIsNumericNotAlphabetical() throws Exception {
        for (int i = 1; i <= 9; i++) {
            products.save(null, new ProductInput("Phone model " + i, phones.id(), "100", "1", "5"));
        }
        refresh();
        assertEquals(List.of(2, 10, 0), rowCounts());
        // As text "10" < "2"; as numbers 0 < 2 < 10.
        sortBy("Products", TableColumn.SortType.ASCENDING);
        assertEquals(List.of("Наушники", "Laptops", "Phones"), rowNames());
        sortBy("Products", TableColumn.SortType.DESCENDING);
        assertEquals(List.of("Phones", "Laptops", "Наушники"), rowNames());
    }

    @Test
    void searchIgnoresCaseIncludingCyrillicAndCanBeCleared() throws Exception {
        search("НАУШ");
        assertEquals(List.of("Наушники"), rowNames());
        assertEquals("1 category", text("#countLabel"));
        assertTrue(onFx(() -> page.lookup("#clearSearchLink").isVisible()));

        search("lap");
        assertEquals(List.of("Laptops"), rowNames());

        search("no such category");
        assertEquals(List.of(), rowNames());
        assertEquals("No categories match your search.", placeholder());
        assertEquals("0 categories", text("#countLabel"));

        runFx(() -> ((Hyperlink) page.lookup("#clearSearchLink")).fire());
        assertEquals(List.of("Laptops", "Phones", "Наушники"), rowNames());
        assertEquals("", onFx(() -> ((TextField) page.lookup("#searchField")).getText()));
        assertFalse(onFx(() -> page.lookup("#clearSearchLink").isVisible()));
    }

    @Test
    void addRefreshesTableSelectsTheNewCategoryAndConfirms() throws Exception {
        dialogs.nextResult = () -> categories.create("Accessories", null);
        runFx(() -> ((Button) page.lookup("#addButton")).fire());

        assertEquals(1, dialogs.editCalls);
        assertNull(dialogs.lastEdited, "Add opens an empty form");
        assertEquals(List.of("Accessories", "Laptops", "Phones", "Наушники"), rowNames());
        assertEquals(List.of(0, 2, 1, 0), rowCounts());
        assertEquals("Accessories", selectedName());
        assertEquals("Category \"Accessories\" added", text("#statusLabel"));
        assertEquals("4 categories", text("#countLabel"));
    }

    @Test
    void cancelledFormChangesNothing() throws Exception {
        dialogs.nextResult = () -> null;
        runFx(() -> ((Button) page.lookup("#addButton")).fire());
        CategorySummary laptopsRow = row("Laptops");
        runFx(() -> controller.edit(laptopsRow));
        assertEquals(2, dialogs.editCalls);
        assertEquals(List.of("Laptops", "Phones", "Наушники"), rowNames());
        assertEquals("", text("#statusLabel"));
    }

    @Test
    void editUpdatesTheRowAndItsProductsShowTheNewName() throws Exception {
        dialogs.nextResult = () -> categories.update(laptops.id(), "Notebooks", "Portable computers");
        CategorySummary laptopsRow = row("Laptops");
        runFx(() -> controller.edit(laptopsRow));

        assertEquals(laptops, dialogs.lastEdited, "Edit opens the form with the category of that row");
        assertEquals(List.of("Notebooks", "Phones", "Наушники"), rowNames());
        assertEquals(2, row("Notebooks").productCount());
        assertEquals("Notebooks", selectedName());
        assertEquals("Category \"Notebooks\" updated", text("#statusLabel"));
        assertEquals("Notebooks", products.search("macbook", null).get(0).categoryName());
    }

    @Test
    void emptyCategoryIsDeletedOnlyAfterConfirmation() throws Exception {
        CategorySummary headphonesRow = row("Наушники");
        dialogs.confirm = false;
        runFx(() -> controller.delete(headphonesRow));
        assertEquals(headphones, dialogs.lastConfirmed);
        assertEquals(3, rowNames().size());
        assertEquals(3, categories.findAll().size());

        dialogs.confirm = true;
        runFx(() -> controller.delete(headphonesRow));
        assertEquals(List.of("Laptops", "Phones"), rowNames());
        assertEquals(2, categories.findAll().size());
        assertEquals("Category \"Наушники\" deleted", text("#statusLabel"));
        assertEquals("2 categories", text("#countLabel"));
        assertEquals(List.of(), dialogs.errors);
    }

    @Test
    void categoryWithProductsExplainsWhyInsteadOfAskingToConfirm() throws Exception {
        CategorySummary laptopsRow = row("Laptops");
        dialogs.confirm = true;
        runFx(() -> controller.delete(laptopsRow));

        assertEquals(List.of("\"Laptops\" cannot be deleted because it contains 2 products. "
                + "Move them to another category or delete them first."), dialogs.errors);
        assertNull(dialogs.lastConfirmed, "no \"Are you sure?\" for a delete that cannot happen");
        assertEquals(List.of("Laptops", "Phones", "Наушники"), rowNames());
        assertEquals("Laptops", selectedName(), "the row stays selected");
        assertEquals(3, categories.findAll().size());
        assertEquals("", text("#statusLabel"));
    }

    @Test
    void categoryDeletedElsewhereIsReportedAndDisappears() throws Exception {
        CategorySummary stale = row("Наушники");
        categories.delete(headphones.id()); // for example removed in another window of the app
        dialogs.confirm = true;
        runFx(() -> controller.delete(stale));
        assertEquals(List.of("This category no longer exists. It may have been deleted."), dialogs.errors);
        assertNull(dialogs.lastConfirmed);
        assertEquals(List.of("Laptops", "Phones"), rowNames());
    }

    @Test
    void rowButtonsAndKeysAreWiredToThisTable() throws Exception {
        layOut();
        runFx(() -> rowButton("edit-action", "Phones").fire());
        assertEquals(phones, dialogs.lastEdited);

        runFx(() -> {
            table().getSelectionModel().select(findRow("Laptops"));
            FxTestSupport.pressKey(table(), KeyCode.ENTER);
        });
        assertEquals(laptops, dialogs.lastEdited);

        dialogs.confirm = true;
        runFx(() -> rowButton("delete-action", "Phones").fire());
        assertEquals(1, dialogs.errors.size(), "Phones holds a product, so its Delete button explains why");

        runFx(() -> {
            table().getSelectionModel().select(findRow("Наушники"));
            FxTestSupport.pressKey(table(), KeyCode.DELETE);
        });
        assertEquals(headphones, dialogs.lastConfirmed);
        assertEquals(List.of("Laptops", "Phones"), rowNames());
    }

    @Test
    void descriptionAndCountCellsAreReadable() throws Exception {
        layOut();
        assertEquals("Portable computers", onFx(() -> cell("Description", "Laptops").getText()));
        assertEquals("Portable computers", onFx(() -> cell("Description", "Laptops").getTooltip().getText()));
        assertEquals("—", onFx(() -> cell("Description", "Phones").getText()));
        assertTrue(muted("Description", "Phones"));
        assertNull(onFx(() -> cell("Description", "Phones").getTooltip()));
        assertEquals("Wireless and wired", onFx(() -> cell("Description", "Наушники").getText()),
                "a multi-line description is shown on one line");
        assertEquals("Wireless\nand wired", onFx(() -> cell("Description", "Наушники").getTooltip().getText()));
        assertFalse(muted("Description", "Наушники"));

        assertEquals("2", onFx(() -> cell("Products", "Laptops").getText()));
        assertFalse(muted("Products", "Laptops"));
        assertEquals("0", onFx(() -> cell("Products", "Наушники").getText()));
        assertTrue(muted("Products", "Наушники"));
    }

    @Test
    void mutedStyleFollowsTheValueWhenSortingMovesRowsIntoOtherCells() throws Exception {
        // Sorting reuses the existing cells for other rows, so a cell that showed a muted value
        // may next show a normal one. Each step below moves a muted value out of its cell.
        layOut();
        sortBy("Products", TableColumn.SortType.ASCENDING);
        layOut();
        assertEquals(List.of("Наушники", "Phones", "Laptops"), rowNames());
        assertTrue(muted("Products", "Наушники"));
        assertFalse(muted("Products", "Laptops"), "Laptops is now in the cell that showed the 0 of Наушники");

        sortBy("Description", TableColumn.SortType.ASCENDING); // the empty description first
        layOut();
        assertEquals(List.of("Phones", "Laptops", "Наушники"), rowNames());
        assertTrue(muted("Description", "Phones"));
        assertFalse(muted("Description", "Laptops"), "Laptops is now in the cell that showed the dash of Phones");
    }

    @Test
    void emptyDatabaseShowsAHelpfulPlaceholder() throws Exception {
        for (Product p : products.search("", null)) {
            products.delete(p.id());
        }
        for (Category c : categories.findAll()) {
            categories.delete(c.id());
        }
        refresh();
        assertEquals(List.of(), rowNames());
        assertEquals("No categories yet. Click \"Add category\" to create the first one.", placeholder());
        assertEquals("0 categories", text("#countLabel"));
    }

    @Test
    void productsPageFilterSeesRenamedAddedAndDeletedCategories() throws Exception {
        // Change categories on this page, the way a user would ...
        dialogs.nextResult = () -> categories.update(laptops.id(), "Notebooks", "Portable computers");
        CategorySummary laptopsRow = row("Laptops");
        runFx(() -> controller.edit(laptopsRow));
        dialogs.nextResult = () -> categories.create("Accessories", null);
        runFx(() -> ((Button) page.lookup("#addButton")).fire());
        dialogs.confirm = true;
        CategorySummary headphonesRow = row("Наушники");
        runFx(() -> controller.delete(headphonesRow));

        // ... then open Products the way the sidebar does, by loading its FXML again.
        FXMLLoader loader = Navigator.loader("products.fxml");
        Parent productsPage = onFx(() -> Navigator.load(loader));
        @SuppressWarnings("unchecked")
        ComboBox<Category> filter = (ComboBox<Category>) productsPage.lookup("#categoryFilter");
        assertEquals(List.of("All categories", "Accessories", "Notebooks", "Phones"),
                onFx(() -> filter.getItems().stream().map(Category::name).toList()));

        runFx(() -> filter.setValue(filter.getItems().get(2)));
        @SuppressWarnings("unchecked")
        TableView<Product> productTable = (TableView<Product>) productsPage.lookup("#productTable");
        assertEquals(List.of("MacBook Air 13 / Notebooks", "ThinkPad X1 / Notebooks"),
                onFx(() -> productTable.getItems().stream().map(p -> p.name() + " / " + p.categoryName()).toList()));
    }

    private Button rowButton(String styleClass, String categoryName) {
        return FxTestSupport.rowButton(table(), styleClass,
                item -> item instanceof CategorySummary s && s.category().name().equals(categoryName));
    }

    /** The rendered cell of the column with this header in the row of this category. */
    private TableCell<?, ?> cell(String columnHeader, String categoryName) {
        for (Node node : table().lookupAll(".table-cell")) {
            if (node instanceof TableCell<?, ?> cell && cell.getTableColumn() != null
                    && columnHeader.equals(cell.getTableColumn().getText())
                    && cell.getTableRow() != null
                    && cell.getTableRow().getItem() instanceof CategorySummary s
                    && s.category().name().equals(categoryName)) {
                return cell;
            }
        }
        throw new AssertionError("No " + columnHeader + " cell in the row of " + categoryName);
    }

    /** Records what the page asked for and answers with prepared results. */
    private static final class FakeDialogs implements CategoriesController.Dialogs {
        Callable<Category> nextResult;
        int editCalls;
        Category lastEdited;
        Category lastConfirmed;
        boolean confirm;
        final List<String> errors = new ArrayList<>();

        @Override
        public Optional<Category> editCategory(Category category) {
            editCalls++;
            lastEdited = category;
            try {
                return Optional.ofNullable(nextResult == null ? null : nextResult.call());
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public boolean confirmDelete(Category category) {
            lastConfirmed = category;
            return confirm;
        }

        @Override
        public void showError(String message) {
            errors.add(message);
        }
    }
}
