package app.view;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import app.ExMain;
import app.model.Entry;
import app.tools.Tools;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.CheckBoxTableCell;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;

public class DataDeleterController {
    @FXML
    private TableView<Entry> entryTable;
    @FXML
    private TableColumn<Entry, String> exam;
    @FXML
    private TableColumn<Entry, String> surgery;
    @FXML
    private TableColumn<Entry, String> date;
    @FXML
    private TableColumn<Entry, String> patientId;
    @FXML
    private TableColumn<Entry, Boolean> check;

    private ExMain mainApp;
    private Stage stage;

    public void setStage(Stage stg) {
        this.stage = stg;
    }

    public void setMainApp(ExMain main) {
        this.mainApp = main;
        this.entryTable.setItems(this.mainApp.getEntryList());
    }

    public void initialize() {
        this.entryTable.setEditable(true);
        this.exam.setCellValueFactory(new PropertyValueFactory<>("entryExam"));
        this.surgery.setCellValueFactory(new PropertyValueFactory<>("entrySurgery"));
        this.date.setCellValueFactory(new PropertyValueFactory<>("entryDate"));
        this.patientId.setCellValueFactory(new PropertyValueFactory<>("entryPatientId"));
        this.check.setCellFactory(CheckBoxTableCell.forTableColumn(this.check));
        this.check.setCellValueFactory(t -> t.getValue().getEntrySelected());
    }

    @FXML
    public void deleteSelectedEntries() {
        // 1. Récupérer uniquement les lignes cochées
        List<Entry> selectedEntries = this.entryTable.getItems().stream()
                .filter(entry -> Boolean.TRUE.equals(entry.getEntrySelected().get()))
                .collect(Collectors.toList());

        if (selectedEntries.isEmpty()) {
            Tools.showEphemereText("Aucune ligne sélectionnée");
            return;
        }

        // 2. Configurer l'alerte avec des rôles de boutons propres (Cancel/OK)
        Alert alert = new Alert(AlertType.CONFIRMATION);
        alert.setTitle("Owex - Message");
        alert.setHeaderText("DELETING DATA");
        alert.setContentText("Are you sure you want to delete these " + selectedEntries.size() + 
                             " entries?\nNote that they will be definitely lost!");

        ButtonType cancelBtn = new ButtonType("Cancel", ButtonData.CANCEL_CLOSE);
        ButtonType deleteBtn = new ButtonType("Delete", ButtonData.OK_DONE);
        alert.getButtonTypes().setAll(cancelBtn, deleteBtn);

        Optional<ButtonType> option = alert.showAndWait();

        // 3. Exécuter la suppression uniquement si l'utilisateur a confirmé
        if (option.orElse(cancelBtn) == deleteBtn) {
            String sql = "DELETE FROM register WHERE id = ?";

            try (Connection conn = Tools.getConnected();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {

                for (Entry entry : selectedEntries) {
                    pstmt.setInt(1, entry.getEntryId());
                    pstmt.addBatch();
                }
                pstmt.executeBatch();

                // Retirer les éléments supprimés de la liste observable et rafraîchir l'accueil
                this.entryTable.getItems().removeAll(selectedEntries);
                Tools.showEphemereText("Entries deleted");
                this.mainApp.getAppHomeController().sumUp();
                this.mainApp.setIsIntervalSet(false);
                this.mainApp.getAppHomeController().giveTodayStatics();
                this.stage.close();

            } catch (SQLException e) {
                e.printStackTrace();
                Tools.showEphemereText("Erreur lors de la suppression");
            }
        }
    }

    @FXML
    public void cancelDelete() {
        this.mainApp.setIsIntervalSet(false);
        this.stage.close();
    }
}
