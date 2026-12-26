package kg.ecla.techmarket.controller;

import java.util.Optional;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Dialog;
import javafx.stage.Window;

import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.service.CategoryService;
import kg.ecla.techmarket.util.FormDialog;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.Navigator;

/** Modal "New category" / "Edit category" dialog. The result is the saved category. */
public final class CategoryFormDialog {

    private final Dialog<Category> dialog;
    private final CategoryFormController form;

    /** @param existing the category to edit, or null to create a new one */
    public CategoryFormDialog(Window owner, CategoryService categories, Category existing) {
        FXMLLoader loader = Navigator.loader("category-form.fxml");
        Parent content = Navigator.load(loader);
        form = loader.getController();
        if (existing != null) {
            form.edit(existing);
        }
        dialog = FormDialog.create(owner,
                Messages.get(existing == null ? "category.new" : "category.edit"), content,
                () -> existing == null
                        ? categories.create(form.name(), form.description())
                        : categories.update(existing.id(), form.name(), form.description()),
                form::showErrors);
    }

    public Optional<Category> showAndWait() {
        return dialog.showAndWait();
    }

    Dialog<Category> dialog() {
        return dialog;
    }
}
