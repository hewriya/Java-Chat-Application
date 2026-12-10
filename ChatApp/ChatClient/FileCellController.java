package com.chatapp.chatapp3gui;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.layout.HBox;
import javafx.scene.shape.SVGPath;

import java.io.IOException;

/**
 * FileCellController - controls how ONE row looks in a file list
 * (for example a "Shared files" list: icon + file name + size).
 *
 * <p><b>How it works:</b> a JavaFX ListView draws each row with a "cell".
 * This class is a custom cell. It loads its layout from FileCell.fxml and,
 * for every item, fills in the file name and size.</p>
 *
 * <p><b>CEP notes:</b>
 * <ul>
 *   <li>Depth of knowledge: custom ListCell, cell re-use (JavaFX re-uses cells
 *       while scrolling, so updateItem() is called many times per cell),
 *       FXML with a code-supplied controller.</li>
 *   <li>Separation of concerns: look = FileCell.fxml, behaviour = this class.</li>
 *   <li><b>Known limitation (be honest in the report):</b> the file size is still a
 *       fixed placeholder ("1.2 MB"). The real file list in this project is built
 *       from server data (FILES_RESPONSE), so this class needs the real size passed
 *       in before it can be used for real files.</li>
 * </ul></p>
 */
public class FileCellController extends ListCell<String> {

    // The fields below are linked to elements in FileCell.fxml by their fx:id.
    @FXML private HBox fileCell;      // the whole row (container)
    @FXML private Label fileName;     // shows the file name
    @FXML private Label fileSize;     // shows the file size
    @FXML private SVGPath fileIcon;   // small file icon drawn as a vector shape

    /** Creates the cell and loads its layout once. */
    public FileCellController() {
        loadFXML();
    }

    /**
     * Loads /FileCell.fxml and tells it to use THIS object as its controller,
     * so the @FXML fields above get connected to the layout.
     *
     * @throws RuntimeException if the FXML file is missing or invalid
     *         (this is a programming error, so the app stops with a clear message)
     */
    private void loadFXML() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/FileCell.fxml"));
            loader.setController(this);
            loader.load();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Called by JavaFX every time this cell must show a (new) item, or become empty.
     * Cells are re-used while scrolling, so this method must always set OR clear
     * everything it shows.
     *
     * @param item  the text for this row (here: the file name); null for an empty row
     * @param empty true if this row has no data
     */
    @Override
    protected void updateItem(String item, boolean empty) {
        super.updateItem(item, empty); // required: lets JavaFX update its own cell state

        if (empty || item == null) {
            // Empty row: show nothing (clears leftovers from a previous item).
            setGraphic(null);
        } else {
            // Parse your file information here
            fileName.setText(item);       // Replace with actual filename
            fileSize.setText("1.2 MB");   // Replace with actual size (placeholder for now)
            setGraphic(fileCell);         // display the row layout inside this cell
        }
    }
}
