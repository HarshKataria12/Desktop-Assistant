module com.zliperai {
    requires javafx.controls;
    requires javafx.fxml;

    opens com.zliperai to javafx.fxml;
    exports com.zliperai;
}
