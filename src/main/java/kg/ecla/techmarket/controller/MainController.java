package kg.ecla.techmarket.controller;

import java.util.Map;

import javafx.animation.FadeTransition;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

import kg.ecla.techmarket.model.User;
import kg.ecla.techmarket.security.Session;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.util.Navigator;

/** Application shell: top bar, sidebar navigation and the swappable content area. */
public class MainController {

    /** Sidebar button ids of the pages that are implemented, mapped to their FXML files. */
    private static final Map<String, String> PAGE_FXML = Map.of(
            "navDashboard", "dashboard.fxml",
            "navProducts", "products.fxml",
            "navCategories", "categories.fxml",
            "navCustomers", "customers.fxml",
            "navOrders", "orders.fxml");

    /** Maps sidebar button ids to page titles (used by the placeholder of modules not built yet). */
    private static final Map<String, String> PAGES = Map.of(
            "navDashboard", "Dashboard",
            "navProducts", "Products",
            "navCategories", "Categories",
            "navCustomers", "Customers",
            "navOrders", "Orders",
            "navReports", "Reports",
            "navSettings", "Settings");

    @FXML private StackPane contentHost;
    @FXML private ToggleGroup navGroup;
    @FXML private ToggleButton navDashboard;
    @FXML private Label avatarLabel;
    @FXML private Label userNameLabel;

    @FXML
    private void initialize() {
        User user = Session.user();
        userNameLabel.setText(user.username());
        avatarLabel.setText(user.username().substring(0, 1).toUpperCase());
        // A ToggleButton can be deselected by clicking it again; keep one page always selected.
        navGroup.selectedToggleProperty().addListener((obs, old, now) -> {
            if (now == null) {
                old.setSelected(true);
            }
        });
        navDashboard.setSelected(true);
        show("navDashboard");
    }

    @FXML
    private void onNavigate(ActionEvent event) {
        show(((Node) event.getSource()).getId());
    }

    @FXML
    private void onLogout() {
        AppContext.auth().logout();
        Navigator.showLogin(null);
    }

    private void show(String pageId) {
        String fxml = PAGE_FXML.get(pageId);
        Parent page = fxml != null ? Navigator.load(Navigator.loader(fxml)) : loadPlaceholder(PAGES.get(pageId));
        contentHost.getChildren().setAll(page);
        FadeTransition fade = new FadeTransition(Duration.millis(180), page);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.play();
    }

    private Parent loadPlaceholder(String title) {
        FXMLLoader loader = Navigator.loader("module-placeholder.fxml");
        Parent root = Navigator.load(loader);
        ((ModulePlaceholderController) loader.getController()).setTitle(title);
        return root;
    }
}
