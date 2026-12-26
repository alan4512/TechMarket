module kg.ecla.techmarket {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires org.xerial.sqlitejdbc;

    // FXML needs reflective access to controllers and to the app's own controls (Icon, CardGrid, StatCard)
    opens kg.ecla.techmarket.controller to javafx.fxml;
    opens kg.ecla.techmarket.util to javafx.fxml;
    exports kg.ecla.techmarket;
}
