module com.chatapp.chatapp3gui {
    requires javafx.controls;
    requires javafx.fxml;

    requires org.controlsfx.controls;
    requires net.synedra.validatorfx;
    requires org.kordamp.ikonli.javafx;
    requires javax.websocket.api;
    requires javafx.graphics;
    requires java.sql;

    opens com.chatapp.chatapp3gui to javafx.fxml;
    exports com.chatapp.chatapp3gui;
}