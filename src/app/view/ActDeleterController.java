
package app.view;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.controlsfx.control.CheckComboBox;

import app.ExMain;
import app.tools.Tools;
import javafx.collections.ListChangeListener;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.stage.Stage;

public class ActDeleterController {
   @FXML
   private CheckComboBox<String> actCombo;
  
   @FXML
   private Button delete;
   private ExMain main;
   private Stage stage;
   private String actToDelete="";
   private Map<String, String> exams = new LinkedHashMap<>();

   public void setStage(Stage stg) {
      this.stage = stg;
   }

   public void setMain(ExMain m) {
      this.main = m;
   }

   public void initialize() {
       exams = this.getAllActs();
      this.actCombo.getItems().addAll(exams.keySet());
      
      actCombo.getCheckModel().getCheckedItems().addListener((ListChangeListener<String>) change -> {
			String examChosen="";
		    while (change.next()) {
				List<String> values=actCombo.getCheckModel().getCheckedItems();
				for(String str: values) {
					examChosen+=(examChosen.isBlank())?str:"/"+str;
				}
		    }
		    
		    this.actToDelete=examChosen;
		});
    
   }

   @FXML
   public void deleteAct() {
	    if (this.actToDelete == null || this.actToDelete.trim().isEmpty()) {
	        return;
	    }

	    String[] exSplit = this.actToDelete.split("/");
	    Connection conn = Tools.getConnected();

	    for (String str : exSplit) {
	        String trimmedItem = str.trim();
	        if (trimmedItem.isEmpty()) {
	            continue;
	        }

	        // Direct O(1) lookup from your map instead of streaming
	        String category = exams.get(trimmedItem);
	        if (category == null) {
	            continue; // Item not found in map
	        }

	        boolean isExam = category.equalsIgnoreCase("Exam");
	        String table = isExam ? "exams" : "surgeries";
	        String colonne = isExam ? "exam" : "surgery";

	        // Concatenate table and column names; use '?' only for the value
	        String sql = "DELETE FROM " + table + " WHERE " + colonne + " = ?";

	        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
	            pstmt.setString(1, trimmedItem);
	            pstmt.executeUpdate();
	        } catch (SQLException e) {
	            e.printStackTrace();
	        }
	    }

	    this.stage.close();
	    this.main.getRegistrationScreenController().populateMainGrid();
	    this.main.getAppHomeController().sumUp();
	}


   @FXML
   public void cancelDelete() {
      this.stage.close();
   }

   public Map<String, String> getAllActs() {
	    Map<String, String> actMap = new LinkedHashMap<>();
	    Connection conn = Tools.getConnected();
	    
	    String sql = "SELECT exam AS act_name, 'Exam' AS category FROM exams " +
	                 "UNION ALL " +
	                 "SELECT surgery AS act_name, 'Surgery' AS category FROM surgeries";

	    try (Statement stm = conn.createStatement();
	         ResultSet rst = stm.executeQuery(sql)) {

	        while (rst.next()) {
	            actMap.put(rst.getString("act_name"), rst.getString("category"));
	        }

	    } catch (SQLException e) {
	        e.printStackTrace();
	    }

	    return actMap;
	}
}
