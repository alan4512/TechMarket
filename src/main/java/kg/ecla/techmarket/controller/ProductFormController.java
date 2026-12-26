package kg.ecla.techmarket.controller;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.function.Supplier;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.model.Product;
import kg.ecla.techmarket.model.ProductInput;
import kg.ecla.techmarket.service.CategoryService;
import kg.ecla.techmarket.service.ProductService;
import kg.ecla.techmarket.service.ValidationException;
import kg.ecla.techmarket.util.Converters;
import kg.ecla.techmarket.util.FieldErrors;
import kg.ecla.techmarket.util.Format;
import kg.ecla.techmarket.util.Messages;

/** The add / edit product form shown inside {@link ProductFormDialog}. */
public class ProductFormController {

    @FXML private Label titleLabel;
    @FXML private Label formError;
    @FXML private TextField nameField;
    @FXML private Label nameError;
    @FXML private ComboBox<Category> categoryBox;
    @FXML private Label categoryError;
    @FXML private TextField priceField;
    @FXML private Label priceError;
    @FXML private TextField quantityField;
    @FXML private Label quantityError;
    @FXML private TextField minStockField;
    @FXML private Label minStockError;

    private FieldErrors errors;
    private CategoryService categoryService;
    private Supplier<Optional<Category>> categoryCreator = Optional::empty;
    /** The product being edited as last read from the database (null when adding); its quantity is the stock shown. */
    private Product loaded;

    @FXML
    private void initialize() {
        categoryBox.setConverter(Converters.displayText(Category::name));
        priceField.setPromptText(Format.input(new BigDecimal("0.00")));
        errors = new FieldErrors(formError)
                .add(ProductService.NAME, nameField, nameError)
                .add(ProductService.CATEGORY, categoryBox, categoryError)
                .add(ProductService.PRICE, priceField, priceError)
                .add(ProductService.QUANTITY, quantityField, quantityError)
                .add(ProductService.MIN_STOCK, minStockField, minStockError);
    }

    /**
     * @param existing        the product to edit, or null to add a new one
     * @param categoryCreator opens the "New category" dialog; returns the created category, if any
     */
    void init(CategoryService categories, Product existing, Supplier<Optional<Category>> categoryCreator) {
        this.categoryService = categories;
        this.categoryCreator = categoryCreator;
        this.loaded = existing;
        reloadCategories();
        if (existing == null) {
            titleLabel.setText(Messages.get("product.add"));
            minStockField.setText(String.valueOf(ProductService.DEFAULT_MIN_STOCK));
        } else {
            titleLabel.setText(Messages.get("product.edit"));
            nameField.setText(existing.name());
            selectCategory(existing.categoryId());
            priceField.setText(Format.input(existing.price()));
            quantityField.setText(String.valueOf(existing.quantity()));
            minStockField.setText(String.valueOf(existing.lowStockThreshold()));
        }
        errors.clearAll();
        Platform.runLater(nameField::requestFocus);
    }

    void setCategoryCreator(Supplier<Optional<Category>> categoryCreator) {
        this.categoryCreator = categoryCreator;
    }

    ProductInput input() {
        Category category = categoryBox.getValue();
        return new ProductInput(nameField.getText(), category == null ? null : category.id(),
                priceField.getText(), quantityField.getText(), minStockField.getText());
    }

    /** The product as the form last loaded it, or null when adding; the service compares its stock when saving. */
    Product loaded() {
        return loaded;
    }

    /**
     * Shows why the product was not saved. If the stock changed while the form was open (an order, for example),
     * the quantity field shows the current stock first, and the next save is compared with it; the other fields
     * keep what the user entered.
     */
    void showErrors(ValidationException e) {
        if (e instanceof ProductService.StockChangedException changed) {
            loaded = changed.current();
            quantityField.setText(String.valueOf(loaded.quantity())); // before the messages: typing clears them
        }
        errors.show(e);
    }

    @FXML
    private void onNewCategory() {
        categoryCreator.get().ifPresent(created -> {
            reloadCategories();
            selectCategory(created.id());
        });
    }

    private void reloadCategories() {
        Category selected = categoryBox.getValue();
        categoryBox.getItems().setAll(categoryService.findAll());
        if (selected != null) {
            selectCategory(selected.id());
        }
    }

    private void selectCategory(long id) {
        categoryBox.getItems().stream().filter(c -> c.id() == id).findFirst().ifPresent(categoryBox::setValue);
    }
}
