package com.chatapp.chatapp3gui;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.InputStream;

public class ChatClient extends Application {

    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader fxmlLoader = new FXMLLoader(ChatClient.class.getResource("Name_3.fxml"));
        Scene scene = new Scene(fxmlLoader.load(), 502, 362);
        stage.setTitle("Login");
        stage.setScene(scene);
        try (InputStream icon = ChatClient.class.getResourceAsStream("icon.png")) {
            if (icon != null) stage.getIcons().add(new Image(icon));
        }
        stage.show();
    }

    @Override
    public void stop() {
        // The WebSocket library starts its own non-daemon threads; without this
        // the program can keep running in the background after the window closes.
        System.exit(0);
    }

    public static void main(String[] args) {
        launch();
    }
}
