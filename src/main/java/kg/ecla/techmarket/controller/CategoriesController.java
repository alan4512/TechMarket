package kg.ecla.techmarket.controller;

import java.util.Optional;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.Scene;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.stage.Window;

import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.model.CategorySummary;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.CategoryService;
import kg.ecla.techmarket.service.ValidationException;
import kg.ecla.techmarket.util.Alerts;
import kg.ecla.techmarket.util.Flash;
import kg.ecla.techmarket.util.RowActions;

/**
 * Categories page: every category with its number of products, search, add / edit / delete.
 * A category that still holds products cannot be deleted; the user is told why instead of being asked
 * to confirm. Like the Products page, the queries run directly on the JavaFX thread (local SQLite).
 */
public class CategoriesController {

    /** Style class for secondary cell text: an empty description or a count of 0. */
    private static final String MUTED = "cell-muted";

    /** Everything on this page that opens a modal window. Tests replace it, because showAndWait() blocks. */
    interface Dialogs {
        Optional<Category> editCategory(Category categoryOrNullForNew);

        boolean confirmDelete(Category category);

        void showError(String message);
    }

    @FXML private Label statusLabel;
    @FXML private TextField searchField;
    @FXML private Hyperlink clearSearchLink;
    @FXML private Label countLabel;
    @FXML private TableView<CategorySummary> categoryTable;
    @FXML private Label placeholderLabel;
    @FXML private TableColumn<CategorySummary, String> nameColumn;
    @FXML private TableColumn<CategorySummary, String> descriptionColumn;
    @FXML private TableColumn<CategorySummary, Integer> productsColumn;
    @FXML private TableColumn<CategorySummary, CategorySummary> actionsColumn;

    private final CategoryService categoryService = AppContext.categories();
    private final ObservableList<CategorySummary> categories = FXCollections.observableArrayList();
    private Dialogs dialogs = new WindowDialogs();

    @FXML
    private void initialize() {
        configureColumns();
        SortedList<CategorySummary> sorted = new SortedList<>(categories);
        sorted.comparatorProperty().bind(categoryTable.comparatorProperty());
        categoryTable.setItems(sorted);
        RowActions.install(categoryTable, actionsColumn, this::edit, this::delete);
        Flash.hideWhenEmpty(statusLabel);
        searchField.textProperty().addListener((obs, old, now) -> reload());
        reload();
    }

    void setDialogs(Dialogs dialogs) {
        this.dialogs = dialogs;
    }

    @FXML
    private void onAdd() {
        dialogs.editCategory(null).ifPresent(saved -> afterSave(saved, "added"));
    }

    @FXML
    private void onClearSearch() {
        searchField.clear(); // the search listener reloads the table
    }

    void edit(CategorySummary row) {
        dialogs.editCategory(row.category()).ifPresent(saved -> afterSave(saved, "updated"));
    }

    void delete(CategorySummary row) {
        Category category = row.category();
        try {
            // A category that still holds products gets its explanation right away, not "Are you sure?" first.
            categoryService.checkCanDelete(category.id());
            if (!dialogs.confirmDelete(category)) {
                return;
            }
            categoryService.delete(category.id());
            reload();
            Flash.show(statusLabel, "Category \"" + category.name() + "\" deleted");
        } catch (ValidationException e) {
            // Refresh first, so the counts behind the message are current (or a vanished category is gone).
            reload();
            selectCategory(category.id());
            dialogs.showError(e.getMessage());
        } catch (DataAccessException e) {
            dialogs.showError("Could not delete the category: " + e.getMessage());
        }
    }

    private void afterSave(Category saved, String action) {
        reload();
        selectCategory(saved.id());
        Flash.show(statusLabel, "Category \"" + saved.name() + "\" " + action);
    }

    private void reload() {
        boolean searching = !searchField.getText().isBlank();
        try {
            categories.setAll(categoryService.search(searchField.getText()));
            placeholderLabel.setText(searching ? "No categories match your search."
                    : "No categories yet. Click \"Add category\" to create the first one.");
        } catch (DataAccessException e) {
            categories.clear();
            placeholderLabel.setText("Could not load categories: " + e.getMessage());
        }
        countLabel.setText(categories.size() == 1 ? "1 category" : categories.size() + " categories");
        clearSearchLink.setVisible(searching);
        clearSearchLink.setManaged(searching);
    }

    private void selectCategory(long id) {
        categoryTable.getItems().stream().filter(s -> s.category().id() == id).findFirst().ifPresent(s -> {
            categoryTable.getSelectionModel().select(s);
            categoryTable.scrollTo(s);
        });
    }

    private void configureColumns() {
        nameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().category().name()));
        descriptionColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().category().description()));
        descriptionColumn.setCellFactory(column -> new DescriptionCell());
        // An Integer (not text) so that sorting by the number of products is numeric: 2 before 10.
        productsColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().productCount()));
        productsColumn.setCellFactory(column -> new ProductCountCell());
    }

    private Window owner() {
        Scene scene = categoryTable.getScene();
        return scene == null ? null : scene.getWindow();
    }

    /** The description on one line (line breaks collapsed) with the full text in a tooltip; a dash if empty. */
    private static final class DescriptionCell extends TableCell<CategorySummary, String> {
        private final Tooltip tooltip = new Tooltip();

        DescriptionCell() {
            tooltip.setWrapText(true);
            tooltip.setMaxWidth(360);
        }

        @Override
        protected void updateItem(String description, boolean empty) {
            super.updateItem(description, empty);
            getStyleClass().remove(MUTED);
            if (empty) {
                setText(null);
                setTooltip(null);
            } else if (description == null || description.isBlank()) {
                setText("—");
                setTooltip(null);
                getStyleClass().add(MUTED);
            } else {
                setText(description.strip().replaceAll("\\s+", " "));
                tooltip.setText(description.strip());
                setTooltip(tooltip);
            }
        }
    }

    /** The number of products; a 0 is muted, so the categories that hold products stand out. */
    private static final class ProductCountCell extends TableCell<CategorySummary, Integer> {
        @Override
        protected void updateItem(Integer count, boolean empty) {
            super.updateItem(count, empty);
            getStyleClass().remove(MUTED);
            if (empty || count == null) {
                setText(null);
                return;
            }
            setText(String.valueOf(count));
            if (count == 0) {
                getStyleClass().add(MUTED);
            }
        }
    }

    /** The real dialogs: category form, delete confirmation and error alert. */
    private final class WindowDialogs implements Dialogs {
        @Override
        public Optional<Category> editCategory(Category category) {
            return new CategoryFormDialog(owner(), categoryService, category).showAndWait();
        }

        @Override
        public boolean confirmDelete(Category category) {
            return Alerts.confirmDelete(owner(), "Delete category?",
                    "\"" + category.name() + "\" will be permanently removed. This cannot be undone.");
        }

        @Override
        public void showError(String message) {
            Alerts.error(owner(), message);
        }
    }
}
