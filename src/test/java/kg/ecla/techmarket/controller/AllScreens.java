package kg.ecla.techmarket.controller;

import static kg.ecla.techmarket.controller.FxTestSupport.onFx;
import static kg.ecla.techmarket.controller.FxTestSupport.runFx;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.StackPane;

import kg.ecla.techmarket.dao.CustomerDao;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.model.CustomerInput;
import kg.ecla.techmarket.model.Order;
import kg.ecla.techmarket.model.OrderItem;
import kg.ecla.techmarket.model.OrderStatus;
import kg.ecla.techmarket.model.Product;
import kg.ecla.techmarket.model.ProductInput;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.util.Alerts;
import kg.ecla.techmarket.util.FormDialog;
import kg.ecla.techmarket.util.Format;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.Navigator;

/**
 * Opens every screen and every dialog of the app one after the other, for checks that all of them must pass:
 * with an empty and with a filled shop, forms also with their error messages. No window is shown.
 */
final class AllScreens {

    @FunctionalInterface
    interface Visitor {
        /**
         * Called on the JavaFX thread, after CSS and layout.
         *
         * @param title the title of a dialog window, or null for a screen
         */
        void visit(String name, Parent root, String title);
    }

    /** What the filled shop contains, and the name of a language; no other words may be missing in the text files. */
    static final Set<String> DATA = Set.of("Audio", "Laptops", "Mini Speaker", "Laptop Air 13", "Headphones X5",
            "Aigul Bekova", "aigul@example.com", "Example Street 5, Bishkek", "Bakyt", "Lost Key", "lost@example.com",
            "admin", "English");

    private static final List<String> PAGES = List.of("navDashboard", "navProducts", "navCategories", "navCustomers",
            "navOrders", "navReports", "navSettings");

    private final Database firstRun;
    private final Database empty;
    private final Database filled;
    private Scene scene;
    private Visitor visitor;

    AllScreens(Path folder) throws Exception {
        firstRun = new Database(folder.resolve("first-run.db"));
        empty = new Database(folder.resolve("empty.db"));
        filled = new Database(folder.resolve("filled.db"));
        AppContext.initialize(empty);
        AppContext.auth().register("admin", "password1".toCharArray(), "password1".toCharArray());
        AppContext.initialize(filled);
        AppContext.auth().register("admin", "password1".toCharArray(), "password1".toCharArray());
        AppContext.auth().login("admin", "password1".toCharArray());
        fill();
    }

    private void fill() throws Exception {
        Category audio = AppContext.categories().create("Audio", null);
        Category laptops = AppContext.categories().create("Laptops", null);
        AppContext.products().save(null, new ProductInput("Mini Speaker", audio.id(), "59.90", "0", "5"));
        Product laptop = AppContext.products().save(null, new ProductInput("Laptop Air 13", laptops.id(), "1299.00", "4", "5"));
        Product headphones = AppContext.products().save(null, new ProductInput("Headphones X5", audio.id(), "179.00", "50", "5"));
        Customer aigul = AppContext.customers().save(null, new CustomerInput("Aigul Bekova", "+996 555 000 001",
                "aigul@example.com", "Example Street 5, Bishkek"));
        AppContext.customers().save(null, new CustomerInput("Bakyt", "+996 555 000 002", null, null));
        // A customer whose phone and address were encrypted with a key that nobody has.
        new CustomerDao(filled, () -> new byte[32]).insert(new Customer(0, "Lost Key", "+996 555 000 003",
                "lost@example.com", "Example Street 5, Bishkek", "2026-12-01", false));
        AppContext.orders().create(aigul.id(), List.of(line(laptop, 1), line(headphones, 3)));
        AppContext.orders().cancel(AppContext.orders().create(aigul.id(), List.of(line(headphones, 1))).id());
    }

    private static OrderItem line(Product product, int quantity) {
        return new OrderItem(product.id(), product.name(), quantity, product.price());
    }

    void visit(double width, double height, Visitor newVisitor) throws Exception {
        visitor = newVisitor;
        openScene(width, height);
        signInAndRegistration();
        AppContext.initialize(empty);
        AppContext.auth().login("admin", "password1".toCharArray());
        pages("empty ");
        dialog("new order in an empty shop", onFx(() -> orderForm().dialog()));
        AppContext.initialize(filled);
        AppContext.auth().login("admin", "password1".toCharArray());
        pages("");
        forms();
        messages();
    }

    /** Only the shell of the app with the dashboard. */
    Parent main(double width, double height) throws Exception {
        openScene(width, height);
        AppContext.initialize(filled);
        AppContext.auth().login("admin", "password1".toCharArray());
        runFx(Navigator::showMain);
        runFx(this::layout);
        return onFx(scene::getRoot);
    }

    private void openScene(double width, double height) throws Exception {
        scene = onFx(() -> {
            Scene s = new Scene(new StackPane(), width, height);
            Navigator.applyTheme(s);
            Navigator.init(s);
            return s;
        });
    }

    private void signInAndRegistration() throws Exception {
        AppContext.initialize(firstRun);
        runFx(Navigator::showStart);
        screen("registration");
        fire("#registerButton");
        waitUntil(() -> node("#errorLabel").isVisible());
        screen("registration with an error");
        AppContext.initialize(filled);
        runFx(Navigator::showRegister);
        screen("closed registration");
        runFx(() -> {
            Navigator.showLogin(null);
            Label warning = (Label) node("#accountsWarning");
            warning.setText(LoginController.multipleAccountsWarning(2));
        });
        fire("#loginButton");
        waitUntil(() -> node("#errorLabel").isVisible());
        screen("sign-in with messages");
    }

    private void pages(String prefix) throws Exception {
        runFx(Navigator::showMain);
        for (String page : PAGES) {
            fire("#" + page);
            FxTestSupport.waitForBackgroundWork(); // the figures of the Dashboard and of the Reports page
            screen(prefix + page);
        }
    }

    private void forms() throws Exception {
        Product headphones = AppContext.products().search("Headphones", null).get(0);
        dialogWithErrors("new product", onFx(() -> productForm(null).dialog()), FormDialog.SAVE);
        dialog("edit product", onFx(() -> productForm(headphones).dialog()));
        stockChanged(headphones);
        dialogWithErrors("new category",
                onFx(() -> new CategoryFormDialog(null, AppContext.categories(), null).dialog()), FormDialog.SAVE);
        dialogWithErrors("new customer", onFx(() -> customerForm(null).dialog()), FormDialog.SAVE);
        Customer lost = AppContext.customers().search("Lost").get(0);
        dialog("edit customer without data", onFx(() -> customerForm(lost).dialog()));
        Dialog<Order> order = onFx(() -> orderForm().dialog());
        dialogWithErrors("new order", order, order.getDialogPane().getButtonTypes().get(0));
        for (OrderStatus status : List.of(OrderStatus.COMPLETED, OrderStatus.CANCELLED)) {
            long id = AppContext.orders().search("", status).get(0).id();
            dialog("details of an order, " + status, onFx(() ->
                    new OrderDetailsDialog(null, AppContext.orders().details(id)).dialog()));
        }
    }

    private void messages() throws Exception {
        dialog("question", onFx(() -> Alerts.deleteConfirmation(null,
                Messages.get("products.delete.question"), Messages.get("list.deleteWarning", "Headphones X5"))));
        dialog("question with own buttons", onFx(() -> Alerts.actionConfirmation(null,
                Messages.get("orders.cancel.question", "#1"), Messages.get("orders.cancel.text", "#1", "Bakyt",
                        Format.money(59.9), Messages.count("count.units", 3)),
                Messages.get("orders.cancel"), Messages.get("orders.cancel.keep"))));
        dialog("error", onFx(() -> Alerts.errorMessage(null, Messages.get("app.databaseUnavailable", "Bakyt"))));
    }

    /** Saving after somebody else changed the stock shows the longest message of all forms. */
    private void stockChanged(Product product) throws Exception {
        Dialog<Product> dialog = onFx(() -> productForm(product).dialog());
        AppContext.products().save(product, new ProductInput(product.name(), product.categoryId(), "179.00",
                String.valueOf(product.quantity() + 1), "5"));
        runFx(() -> ((TextField) dialog.getDialogPane().getContent().lookup("#quantityField")).setText("77"));
        dialogWithErrors("stock changed", dialog, FormDialog.SAVE);
    }

    private static ProductFormDialog productForm(Product product) {
        return new ProductFormDialog(null, AppContext.products(), AppContext.categories(), product);
    }

    private static CustomerFormDialog customerForm(Customer customer) {
        return new CustomerFormDialog(null, AppContext.customers(), customer);
    }

    private static OrderFormDialog orderForm() {
        return new OrderFormDialog(null, AppContext.orders(), AppContext.customers(), AppContext.products());
    }

    /** The errors appear in a dialog that is open already; its window then adapts to them. */
    private void dialogWithErrors(String name, Dialog<?> dialog, ButtonType save) throws Exception {
        open(dialog.getDialogPane());
        runFx(() -> ((Button) dialog.getDialogPane().lookupButton(save)).fire());
        runFx(() -> sizeToScene(dialog.getDialogPane()));
        show(name, dialog);
    }

    /** The window of a dialog that opens: twice, because the buttons get a common width in the first layout. */
    private static void open(DialogPane pane) throws Exception {
        for (int i = 0; i < 2; i++) {
            runFx(() -> sizeToScene(pane));
        }
    }

    /**
     * What JavaFX does with a window that opens, and with Window.sizeToScene(), which the forms call after an
     * error message appeared. JavaFX sometimes corrects the height of a new window later, but not always.
     */
    private static void sizeToScene(DialogPane pane) {
        pane.applyCss();
        double width = pane.prefWidth(-1);
        pane.resize(width, pane.prefHeight(pane.getContentBias() == Orientation.HORIZONTAL ? width : -1));
        pane.layout();
    }

    private void dialog(String name, Dialog<?> dialog) throws Exception {
        open(dialog.getDialogPane());
        show(name, dialog);
    }

    private void show(String name, Dialog<?> dialog) throws Exception {
        DialogPane pane = dialog.getDialogPane();
        runFx(() -> {
            pane.layout(); // with the column widths that TableCells.fitHeadings found after the first layout
            visitor.visit(name, pane, dialog.getTitle());
        });
    }

    private void screen(String name) throws Exception {
        runFx(this::layout);
        runFx(this::layout);
        runFx(() -> visitor.visit(name, scene.getRoot(), null));
    }

    private void layout() {
        scene.getRoot().applyCss();
        scene.getRoot().layout();
    }

    private Node node(String id) {
        return scene.getRoot().lookup(id);
    }

    private void fire(String id) throws Exception {
        runFx(() -> {
            if (node(id) instanceof ToggleButton page) {
                page.fire();
            } else {
                ((Button) node(id)).fire();
            }
        });
    }

    private static void waitUntil(FxTestSupport.FxCall<Boolean> condition) throws Exception {
        long deadline = System.currentTimeMillis() + 10_000;
        while (!onFx(condition)) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("The screen did not become ready");
            }
            Thread.sleep(20);
        }
    }

    /** Every node below the root that can be seen, for example no message label that is hidden for now. */
    static void walk(Node node, java.util.function.Consumer<Node> action) {
        if (!node.isVisible()) {
            return;
        }
        action.accept(node);
        if (node instanceof Parent parent) {
            parent.getChildrenUnmodifiable().forEach(child -> walk(child, action));
        }
    }

    /** What the user would type or is asked to type. */
    static String prompt(Node node) {
        return node instanceof TextInputControl field ? field.getPromptText() : null;
    }
}
