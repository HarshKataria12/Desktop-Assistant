module com.zliperai {

    requires javafx.controls;
    requires javafx.fxml;
    requires java.net.http;
    requires com.fasterxml.jackson.databind;

    opens com.zliperai to javafx.fxml,
        com.fasterxml.jackson.databind;

    exports com.zliperai;
}