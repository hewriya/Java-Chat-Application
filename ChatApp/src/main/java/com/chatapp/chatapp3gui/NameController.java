package com.chatapp.chatapp3gui;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.InputStream;
import java.util.regex.Pattern;

public class NameController {
    /** Same rule the server enforces. */
    private static final Pattern VALID_NAME = Pattern.compile("^[\\p{L}\\p{N}_.-]{1,30}$");

    private static String name;

    @FXML
    public TextField txt_name;

    @FXML
    public Button btn_enter;

    public void sendName(ActionEvent event) {
        String entered = txt_name.getText() == null ? "" : txt_name.getText().trim();

        if (entered.isEmpty()) {
            showError("Empty Username", "Please enter a username.");
        } else if (!VALID_NAME.matcher(entered).matches()) {
            showError("Invalid Username",
                    "Use 1-30 letters, digits, '_', '.' or '-' (no spaces or other symbols).");
        } else {
            name = entered;
            openNext(event);
        }
    }

    private void showError(String title, String text) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(text);
        alert.show();
    }

    public static String getName() {
        return name;
    }

    public void openNext(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("GUIN.fxml"));
            Parent root = loader.load();

            Stage stage = new Stage();
            stage.setTitle("Chat App");
            try (InputStream icon = ChatClient.class.getResourceAsStream("icon.png")) {
                if (icon != null) stage.getIcons().add(new Image(icon));
            }
            stage.setScene(new Scene(root));
            stage.show();

            ((Stage) ((Node) event.getSource()).getScene().getWindow()).close();
        } catch (IOException e) {
            e.printStackTrace();
            showError("Error", "Could not open the chat window: " + e.getMessage());
        }
    }
}
