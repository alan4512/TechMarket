module kg.ecla.techmarket {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires org.xerial.sqlitejdbc;

    // FXML needs reflective access to controllers
    opens kg.ecla.techmarket.controller to javafx.fxml;
    exports kg.ecla.techmarket;
}
