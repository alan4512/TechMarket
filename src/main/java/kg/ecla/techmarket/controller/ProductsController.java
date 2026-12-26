package kg.ecla.techmarket.controller;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Window;

import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.model.Product;
import kg.ecla.techmarket.model.StockStatus;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.CategoryService;
import kg.ecla.techmarket.service.ProductService;
import kg.ecla.techmarket.service.ValidationException;
import kg.ecla.techmarket.util.Alerts;
import kg.ecla.techmarket.util.Converters;
import kg.ecla.techmarket.util.Flash;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.RowActions;
import kg.ecla.techmarket.util.TableCells;

/**
 * Products page: table with search and category filter, add / edit / delete.
 * SQLite is local and these queries take a few milliseconds, so they run directly on the JavaFX
 * thread; this keeps results in the order the user typed them.
 */
public class ProductsController {

    /** Filter entry meaning "no category filter"; real categories have ids from 1. */
    private final Category allCategories = new Category(0, Messages.get("products.allCategories"), null);

    /** Everything on this page that opens a modal window. Tests replace it, because showAndWait() blocks. */
    interface Dialogs {
        Optional<Product> editProduct(Product productOrNullForNew);

        boolean confirmDelete(Product product);

        void showError(String message);
    }

    @FXML private Label statusLabel;
    @FXML private TextField searchField;
    @FXML private ComboBox<Category> categoryFilter;
    @FXML private Hyperlink clearFiltersLink;
    @FXML private Label countLabel;
    @FXML private TableView<Product> productTable;
    @FXML private Label placeholderLabel;
    @FXML private TableColumn<Product, String> nameColumn;
    @FXML private TableColumn<Product, String> categoryColumn;
    @FXML private TableColumn<Product, BigDecimal> priceColumn;
    @FXML private TableColumn<Product, Integer> quantityColumn;
    @FXML private TableColumn<Product, Integer> minStockColumn;
    @FXML private TableColumn<Product, StockStatus> statusColumn;
    @FXML private TableColumn<Product, Product> actionsColumn;

    private final ProductService productService = AppContext.products();
    private final CategoryService categoryService = AppContext.categories();
    private final ObservableList<Product> products = FXCollections.observableArrayList();
    private Dialogs dialogs = new WindowDialogs();
    private boolean suppressReload;

    @FXML
    private void initialize() {
        configureColumns();
        SortedList<Product> sorted = new SortedList<>(products);
        sorted.comparatorProperty().bind(productTable.comparatorProperty());
        productTable.setItems(sorted);
        TableCells.fitHeadings(productTable);
        RowActions.install(productTable, actionsColumn, this::edit, this::delete);
        Flash.hideWhenEmpty(statusLabel);
        categoryFilter.setConverter(Converters.displayText(Category::name));
        refreshCategoryFilter();
        categoryFilter.valueProperty().addListener((obs, old, now) -> reloadUnlessSuppressed());
        searchField.textProperty().addListener((obs, old, now) -> reloadUnlessSuppressed());
        reload();
    }

    void setDialogs(Dialogs dialogs) {
        this.dialogs = dialogs;
    }

    @FXML
    private void onAdd() {
        dialogs.editProduct(null).ifPresent(saved -> afterSave(saved, "products.added"));
    }

    @FXML
    private void onClearFilters() {
        suppressReload = true;
        try {
            searchField.clear();
            categoryFilter.setValue(allCategories);
        } finally {
            suppressReload = false;
        }
        reload();
    }

    /**
     * Opens the form with the product as it is now in the database, not as the table loaded it: the stock may have
     * changed since then (an order, for example), and the form's save is compared with the stock it shows.
     */
    void edit(Product product) {
        Product current;
        try {
            current = productService.find(product.id());
        } catch (ValidationException e) {
            reload();
            dialogs.showError(e.getMessage());
            return;
        } catch (DataAccessException e) {
            dialogs.showError(Messages.get("products.open.failed", e.getMessage()));
            return;
        }
        dialogs.editProduct(current).ifPresent(saved -> afterSave(saved, "products.updated"));
    }

    void delete(Product product) {
        if (!dialogs.confirmDelete(product)) {
            return;
        }
        try {
            productService.delete(product.id());
            reload();
            Flash.show(statusLabel, Messages.get("products.deleted", product.name()));
        } catch (ValidationException e) {
            dialogs.showError(e.getMessage());
        } catch (DataAccessException e) {
            dialogs.showError(Messages.get("products.delete.failed", e.getMessage()));
        }
    }

    private void afterSave(Product saved, String messageKey) {
        suppressReload = true;
        try {
            refreshCategoryFilter(); // the form may have created a new category
        } finally {
            suppressReload = false;
        }
        reload();
        selectProduct(saved.id());
        Flash.show(statusLabel, Messages.get(messageKey, saved.name()));
    }

    private void reloadUnlessSuppressed() {
        if (!suppressReload) {
            reload();
        }
    }

    private void reload() {
        boolean filtered = isFiltered();
        try {
            products.setAll(productService.search(searchField.getText(), selectedCategoryId()));
            placeholderLabel.setText(Messages.get(filtered ? "products.noMatch" : "products.empty"));
        } catch (DataAccessException e) {
            products.clear();
            placeholderLabel.setText(Messages.get("products.notLoaded", e.getMessage()));
        }
        countLabel.setText(Messages.count("count.products", products.size()));
        clearFiltersLink.setVisible(filtered);
        clearFiltersLink.setManaged(filtered);
    }

    /** Re-reads categories into the filter and keeps the current choice if it still exists. */
    private void refreshCategoryFilter() {
        Long selectedId = selectedCategoryId();
        List<Category> items = new ArrayList<>();
        items.add(allCategories);
        try {
            items.addAll(categoryService.findAll());
        } catch (DataAccessException e) {
            placeholderLabel.setText(Messages.get("products.categoriesNotLoaded", e.getMessage()));
        }
        categoryFilter.getItems().setAll(items);
        categoryFilter.setValue(items.stream()
                .filter(c -> selectedId != null && c.id() == selectedId)
                .findFirst()
                .orElse(allCategories));
    }

    private Long selectedCategoryId() {
        Category category = categoryFilter.getValue();
        return category == null || category.id() <= 0 ? null : category.id();
    }

    private boolean isFiltered() {
        return !searchField.getText().isBlank() || selectedCategoryId() != null;
    }

    private void selectProduct(long id) {
        productTable.getItems().stream().filter(p -> p.id() == id).findFirst().ifPresent(p -> {
            productTable.getSelectionModel().select(p);
            productTable.scrollTo(p);
        });
    }

    private void configureColumns() {
        nameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().name()));
        nameColumn.setCellFactory(column -> TableCells.optionalText());
        categoryColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().categoryName()));
        categoryColumn.setCellFactory(column -> TableCells.optionalText());
        // Typed values (not formatted strings) so that sorting by price or quantity is numeric.
        priceColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().price()));
        priceColumn.setCellFactory(column -> TableCells.money());
        quantityColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().quantity()));
        quantityColumn.setCellFactory(column -> TableCells.number());
        minStockColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().lowStockThreshold()));
        minStockColumn.setCellFactory(column -> TableCells.number());
        statusColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().stockStatus()));
        statusColumn.setCellFactory(column -> TableCells.badge(StockStatus::label, ProductsController::badgeStyle));
    }

    /** The badge colour of a stock status: green, amber or red. Also used by the Reports page. */
    static String badgeStyle(StockStatus status) {
        return switch (status) {
            case IN_STOCK -> "badge-success";
            case LOW_STOCK -> "badge-warn";
            case OUT_OF_STOCK -> "badge-danger";
        };
    }

    private Window owner() {
        Scene scene = productTable.getScene();
        return scene == null ? null : scene.getWindow();
    }

    /** The real dialogs: product form, delete confirmation and error alert. */
    private final class WindowDialogs implements Dialogs {
        @Override
        public Optional<Product> editProduct(Product product) {
            return new ProductFormDialog(owner(), productService, categoryService, product).showAndWait();
        }

        @Override
        public boolean confirmDelete(Product product) {
            return Alerts.confirmDelete(owner(), Messages.get("products.delete.question"),
                    Messages.get("list.deleteWarning", product.name()));
        }

        @Override
        public void showError(String message) {
            Alerts.error(owner(), message);
        }
    }
}
