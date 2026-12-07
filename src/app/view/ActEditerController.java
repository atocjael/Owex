package app.view;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import app.ExMain;
import app.tools.Tools;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

public class ActEditerController {

    @FXML
    private ComboBox<String> chooser;

    @FXML
    private Label id;

    @FXML
    private TextField price;

    @FXML
    private ComboBox<Boolean> shown;

    @FXML
    private ComboBox<String> type;
    
    private String currentTable ;
    
    private ExMain main; 
    
    private Stage stage; 
    
    public void setMain(ExMain m) {
    	this.main=m;
    }
    
    public void setStage(Stage stg) {
    	this.stage=stg;
    }
    
    public void initialize() {
    	List<String> exams=getExamNames();
    	chooser.getItems().clear();
    	chooser.getItems().addAll(exams);
    	chooser.setEditable(false);
    	shown.getItems().clear();
    	shown.getItems().addAll(List.of(true, false));
    	
    	type.getItems().clear();
    	type.getItems().addAll(List.of("Exam", "Surgery"));
    	
    	handleComboChanges();
    	
    }
    
    public List<String> getExamNames() {
        List<String> examList = new ArrayList<>();
        String sql = "SELECT exam AS name FROM exams UNION ALL SELECT surgery AS name FROM surgeries";

        try (Connection conn = Tools.getConnected();
             Statement stm = conn.createStatement();
             ResultSet rst = stm.executeQuery(sql)) {

            while (rst.next()) {
                examList.add(rst.getString("name"));
            }

        } catch (SQLException e) {
            // Idéalement, utilise un logger (ex: Logger.getLogger(...)) plutôt que printStackTrace()
            e.printStackTrace();
        }

        return examList;
    }

    public void handleComboChanges() {
        this.chooser.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && !newVal.isEmpty()) {
                loadItemDetails(newVal);
            }
        });
    }
    
    
    private void loadItemDetails(String selectedName) {
        // Queries both tables and tags which table the match came from
        String sql = "SELECT id, price, shown, 'exams' AS source_table FROM exams WHERE exam = ? " +
                     "UNION ALL " +
                     "SELECT id, price, shown, 'surgeries' AS source_table FROM surgeries WHERE surgery = ?";

        try (Connection conn = Tools.getConnected();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, selectedName);
            pstmt.setString(2, selectedName);

            try (ResultSet rst = pstmt.executeQuery()) {
                if (rst.next()) {
                    currentTable = rst.getString("source_table");

                    id.setText(String.valueOf(rst.getInt("id")));
                    price.setText(String.valueOf(rst.getDouble("price")));
                    shown.setValue(rst.getBoolean("shown"));

                    // Set the type ComboBox based on which table it came from
                    if ("exams".equals(currentTable)) {
                        type.setValue("Exam");
                    } else {
                        type.setValue("Surgery");
                    }
                    
                    chooser.setEditable(true);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    @FXML
    public void handleSave() {
        if (currentTable.isEmpty() || id.getText().isEmpty()) {
            return; // Nothing selected
        }

        // Get the edited name directly from the ComboBox text editor
        String newName = chooser.getEditor().getText().trim();
        if (newName.isEmpty()) {
            new Alert(Alert.AlertType.WARNING, "Name cannot be empty!").showAndWait();
            return;
        }

        int itemId = Integer.parseInt(id.getText());
        double newPrice = Double.parseDouble(price.getText().trim());
        boolean isShown = shown.getValue();

        // Determine the name column based on the active table ("exam" or "surgery")
        String nameColumn = "exams".equals(currentTable) ? "exam" : "surgery";

        String updateSql = "UPDATE " + currentTable + 
                           " SET " + nameColumn + " = ?, price = ?, shown = ? WHERE id = ?";

        try (Connection conn = Tools.getConnected();
             PreparedStatement pstmt = conn.prepareStatement(updateSql)) {

            pstmt.setString(1, newName);
            pstmt.setDouble(2, newPrice);
            pstmt.setBoolean(3, isShown);
            pstmt.setInt(4, itemId);

            int rows = pstmt.executeUpdate();
            if (rows > 0) {
                // Refresh the ComboBox list so the updated name appears immediately
                refreshComboBox(newName);
                
                Alert alert = new Alert(Alert.AlertType.INFORMATION, "Saved successfully!");
                alert.showAndWait();
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    
    
    private void refreshComboBox(String updatedName) {
        // Temporarily disable editing while updating items to avoid UI glitches
        chooser.setEditable(false);
        chooser.getItems().setAll(getExamNames());
        chooser.setValue(updatedName);
    }
    
    @FXML
    public void handleCancel() {
    	this.stage.close();
    	 this.main.getRegistrationScreenController().populateMainGrid();
    }





}