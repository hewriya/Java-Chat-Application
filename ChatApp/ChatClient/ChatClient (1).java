package com.chatapp.chatapp3gui;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.InputStream;

/**
 * ChatClient - entry point of the JavaFX desktop client.
 *
 * <p><b>What it does:</b> opens the first window (the Login / Sign-up screen,
 * defined in Name_3.fxml). After a successful login, NameController /
 * ChatAppControllerV2 take over and show the main chat window.</p>
 *
 * <p><b>Where it fits (CEP - system design):</b>
 * <pre>
 *   ChatClient (start window)  -->  NameController (login / sign-up)
 *        -->  ChatAppControllerV2 (chat UI + WebSocket connection to the server)
 * </pre>
 * The UI follows the MVC idea: FXML files = View (layout), controller classes =
 * logic, and the server (ChatEndpoint + MySQL) = data/back end. This keeps the
 * layout separate from the code, so either can be changed without breaking the other.</p>
 *
 * <p><b>CEP notes:</b>
 * <ul>
 *   <li>Depth of knowledge: JavaFX application life cycle (start / stop),
 *       FXML loading, threads started by the WebSocket library.</li>
 *   <li>Interaction of components: this class only starts the UI; networking
 *       lives in the controller, and the rules (passwords, delivery) live on the server.</li>
 * </ul></p>
 */
public class ChatClient extends Application {

    /**
     * Called by JavaFX when the program starts (on the JavaFX Application Thread).
     * Builds and shows the login window.
     *
     * @param stage the main window supplied by JavaFX
     * @throws IOException if Name_3.fxml cannot be found or loaded
     */
    @Override
    public void start(Stage stage) throws IOException {
        // Load the login screen layout from Name_3.fxml (same package as this class).
        FXMLLoader fxmlLoader = new FXMLLoader(ChatClient.class.getResource("Name_3.fxml"));

        // Create the scene (window content) with a fixed size of 502 x 362 pixels.
        Scene scene = new Scene(fxmlLoader.load(), 502, 362);
        stage.setTitle("Login");
        stage.setScene(scene);

        // The window icon is optional: if icon.png is missing, the app still runs.
        // try-with-resources closes the file stream automatically.
        try (InputStream icon = ChatClient.class.getResourceAsStream("icon.png")) {
            if (icon != null) stage.getIcons().add(new Image(icon));
        }
        stage.show();
    }

    /**
     * Called by JavaFX when the window is closed.
     */
    @Override
    public void stop() {
        // The WebSocket library starts its own non-daemon threads; without this
        // the program can keep running in the background after the window closes.
        // System.exit(0) stops every thread, so closing the window really quits the app.
        System.exit(0);
    }

    /**
     * Normal Java entry point. launch() starts JavaFX, which then calls start().
     * (When the app is packaged as a jar, Launcher.java calls this method.)
     */
    public static void main(String[] args) {
        launch();
    }
}
