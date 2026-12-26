package kg.ecla.techmarket.controller;

import java.util.Optional;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Dialog;
import javafx.stage.Window;

import kg.ecla.techmarket.model.Product;
import kg.ecla.techmarket.service.CategoryService;
import kg.ecla.techmarket.service.ProductService;
import kg.ecla.techmarket.util.FormDialog;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.Navigator;

/** Modal "Add product" / "Edit product" dialog. The result is the saved product. */
public final class ProductFormDialog {

    private final Dialog<Product> dialog;
    private final ProductFormController form;

    /** @param existing the product to edit, or null to add a new one */
    public ProductFormDialog(Window owner, ProductService products, CategoryService categories, Product existing) {
        FXMLLoader loader = Navigator.loader("product-form.fxml");
        Parent content = Navigator.load(loader);
        form = loader.getController();
        // The category dialog opens on top of this dialog, so its owner is this dialog's window.
        form.init(categories, existing,
                () -> new CategoryFormDialog(content.getScene().getWindow(), categories, null).showAndWait());
        dialog = FormDialog.create(owner,
                Messages.get(existing == null ? "product.add" : "product.edit"), content,
                () -> products.save(form.loaded(), form.input()), form::showErrors);
    }

    public Optional<Product> showAndWait() {
        return dialog.showAndWait();
    }

    Dialog<Product> dialog() {
        return dialog;
    }

    ProductFormController form() {
        return form;
    }
}
