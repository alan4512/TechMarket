package kg.ecla.techmarket.controller;

import java.util.Optional;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Dialog;
import javafx.stage.Window;

import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.service.CategoryService;
import kg.ecla.techmarket.util.FormDialog;
import kg.ecla.techmarket.util.Navigator;

/** Modal "New category" dialog. The result is the created category. */
public final class CategoryFormDialog {

    private final Dialog<Category> dialog;
    private final CategoryFormController form;

    public CategoryFormDialog(Window owner, CategoryService categories) {
        FXMLLoader loader = Navigator.loader("category-form.fxml");
        Parent content = Navigator.load(loader);
        form = loader.getController();
        dialog = FormDialog.create(owner, "New category", content,
                () -> categories.create(form.name(), form.description()), form::showErrors);
    }

    public Optional<Category> showAndWait() {
        return dialog.showAndWait();
    }

    Dialog<Category> dialog() {
        return dialog;
    }
}
