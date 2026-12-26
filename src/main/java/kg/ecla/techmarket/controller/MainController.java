package kg.ecla.techmarket.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javafx.animation.FadeTransition;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import kg.ecla.techmarket.model.User;
import kg.ecla.techmarket.security.Session;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.util.Navigator;

/** Application shell: the sidebar with the navigation and the swappable content area. */
public class MainController {

    /** Sidebar button ids, mapped to the FXML files of their pages. */
    private static final Map<String, String> PAGE_FXML = Map.of(
            "navDashboard", "dashboard.fxml",
            "navProducts", "products.fxml",
            "navCategories", "categories.fxml",
            "navCustomers", "customers.fxml",
            "navOrders", "orders.fxml",
            "navReports", "reports.fxml",
            "navSettings", "settings.fxml");

    /** Below this width the sidebar shows only its icons, which leaves the pages enough room for their tables. */
    private static final double COMPACT_BELOW = 1160;
    private static final PseudoClass COMPACT = PseudoClass.getPseudoClass("compact");

    @FXML private BorderPane shell;
    @FXML private StackPane contentHost;
    @FXML private VBox sidebar;
    @FXML private ToggleGroup navGroup;
    @FXML private ToggleButton navDashboard;
    @FXML private ToggleButton navSettings;
    @FXML private VBox brandText;
    @FXML private Label menuCaption;
    @FXML private VBox userText;
    @FXML private Button logoutButton;
    @FXML private Label avatarLabel;
    @FXML private Label userNameLabel;

    private Object pageController;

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
        shell.widthProperty().addListener((obs, old, now) -> setCompact(now.doubleValue() < COMPACT_BELOW));
        navDashboard.setSelected(true);
        show("navDashboard");
    }

    /** Icons only, with the texts as tooltips, or icons and texts. */
    private void setCompact(boolean compact) {
        sidebar.pseudoClassStateChanged(COMPACT, compact);
        for (Node text : List.of(brandText, menuCaption, userText)) {
            text.setVisible(!compact);
            text.setManaged(!compact);
        }
        avatarLabel.setTooltip(compact ? new Tooltip(userNameLabel.getText()) : null);
        List<ButtonBase> buttons = new ArrayList<>(List.of(logoutButton));
        navGroup.getToggles().forEach(toggle -> buttons.add((ToggleButton) toggle));
        for (ButtonBase button : buttons) {
            button.setContentDisplay(compact ? ContentDisplay.GRAPHIC_ONLY : ContentDisplay.LEFT);
            button.setTooltip(compact ? new Tooltip(button.getText()) : null);
        }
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

    /** Opens the Settings page, as a click on it would. */
    SettingsController openSettings() {
        navSettings.setSelected(true);
        show(navSettings.getId());
        return (SettingsController) pageController;
    }

    /** The controller of the page that is open now; for tests. */
    Object pageController() {
        return pageController;
    }

    private void show(String pageId) {
        FXMLLoader loader = Navigator.loader(PAGE_FXML.get(pageId));
        Parent page = Navigator.load(loader);
        pageController = loader.getController();
        contentHost.getChildren().setAll(page);
        sidebar.disableProperty().unbind();
        if (pageController instanceof SettingsController settings) {
            // Nobody may leave the page or log out in the middle of a backup or restore.
            sidebar.disableProperty().bind(settings.busyProperty());
        }
        FadeTransition fade = new FadeTransition(Duration.millis(180), page);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.play();
    }
}
