package app.view;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.controlsfx.control.CheckComboBox;

import app.ExMain;
import app.tools.Tools;
import javafx.collections.ListChangeListener;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.stage.Stage;

public class ActScreenVisibilityController {
   @FXML
   private CheckComboBox<String> examCombo;
   private ExMain mainApp;
   private Stage stage;
   public String examToHide="";
   Map<String, String> exams = new LinkedHashMap<>();
   Connection conn;
   @FXML
   private ComboBox<String> action;
   
   @FXML
   private Button saveBtn;

   public void setMain(ExMain main) {
      this.mainApp = main;
   }

   public void setStage(Stage stg) {
      this.stage = stg;
      this.stage.setOnCloseRequest((e) -> {
         this.mainApp.setIsOperativePeriodeSet(false);
      });
   }

   public void initialize() {
	  action.getItems().addAll(List.of("Show","Hide"));
	  
	  action.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) -> {
		    if (newValue != null) {
		        // "Hide" -> true, "Show" -> false
		        boolean isShown = newValue.equalsIgnoreCase("Hide");
		        saveBtn.setText(newValue);

		        try (Connection conn = Tools.getConnected()) {
		            exams = getRecords(conn, isShown);
		            for(String string : exams.keySet()) {
		      		  this.examCombo.getItems().add(string);
		      	  	}

		        } catch (SQLException e) {
		            e.printStackTrace();
		        }
		    }
		});
	  
	  
      
      examCombo.getCheckModel().getCheckedItems().addListener((ListChangeListener<String>) change -> {
			String examChosen="";
		    while (change.next()) {
				List<String> values=examCombo.getCheckModel().getCheckedItems();
				for(String str: values) {
					examChosen+=(examChosen.isBlank())?str:"/"+str;
				}
		    }
		    
		    this.examToHide=examChosen;
		});
      
      
   }
   
   @FXML
   public void handleHide() {
	    if (this.examToHide == null || this.examToHide.trim().isEmpty()) {
	        return;
	    }
	    String chosenAction =action.getValue().trim();
	    String[] exSplit = this.examToHide.split("/");

	    for (String str : exSplit) {
	        String trimmedItem = str.trim();
	        if (trimmedItem.isEmpty()) {
	            continue;
	        }
	        
	        List<String> examsOnly = exams.entrySet().stream()
	                .filter(entry -> entry.getValue().equals("Exam"))
	                .map(Map.Entry::getKey)
	                .toList();

	        boolean isExam =examsOnly.contains(trimmedItem);
	        String table = isExam ? "exams" : "surgeries";
	        String colonne = isExam ? "exam" : "surgery";
	        
	        boolean show=chosenAction.equals("Hide")?false:true;
	        
	        
	        String sql = "UPDATE " + table + " SET shown =? WHERE " + colonne + " = ?";

	        try (Connection conn = Tools.getConnected();
	        	     PreparedStatement pstmt = conn.prepareStatement(sql)) {
	        	    
	        	    pstmt.setBoolean(1, show);
	        	    pstmt.setString(2, trimmedItem);
	        	    
	        	    pstmt.executeUpdate();
	        	} catch (SQLException e) {
	        	    e.printStackTrace();
	        	}
	    }

	    // Exécutés une seule fois une fois toutes les mises à jour terminées
	    this.mainApp.getRegistrationScreenController().populateMainGrid();
	    this.stage.close();
	}

   
   @FXML
   public void handleCancel() {
	   stage.close();
   }
   
   public Map<String, String> getRecords(Connection conn, boolean isShown) throws SQLException {
       Map<String, String> results = new LinkedHashMap<>();

       String query = "SELECT exam AS item_name, 'Exam' AS category FROM exams WHERE shown = ? " +
                      "UNION ALL " +
                      "SELECT surgery AS item_name, 'Surgery' AS category FROM surgeries WHERE shown = ?";

       try (PreparedStatement pstmt = conn.prepareStatement(query)) {
           pstmt.setBoolean(1, isShown);
           pstmt.setBoolean(2, isShown);
           	
           try (ResultSet rs = pstmt.executeQuery()) {
               while (rs.next()) {
                   String name = rs.getString("item_name");
                   String category = rs.getString("category");
                   results.put(name, category);
               }
           }
       }

       return results;
   }

}
