package com.chatapp.chatapp3gui;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.layout.HBox;
import javafx.scene.shape.SVGPath;

import java.io.IOException;

public class FileCellController extends ListCell<String> {
    @FXML private HBox fileCell;
    @FXML private Label fileName;
    @FXML private Label fileSize;
    @FXML private SVGPath fileIcon;

    public FileCellController() {
        loadFXML();
    }

    private void loadFXML() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/FileCell.fxml"));
            loader.setController(this);
            loader.load();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    protected void updateItem(String item, boolean empty) {
        super.updateItem(item, empty);

        if(empty || item == null) {
            setGraphic(null);
        } else {
            // Parse your file information here
            fileName.setText(item); // Replace with actual filename
            fileSize.setText("1.2 MB"); // Replace with actual size
            setGraphic(fileCell);
        }
    }
}