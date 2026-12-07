package app.view;

import java.awt.Dimension;
import java.awt.Toolkit;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.UnaryOperator;

import app.ExMain;
import app.tools.Tools;
import javafx.beans.binding.BooleanBinding;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextFormatter.Change;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.StringConverter;

public class RegistrationScreenController {
    @FXML
    private GridPane mainGrid;
    @FXML
    private Button register;

    private final Label patientIdLabel = new Label("Patient ID");
    private final TextField patientIdText = new TextField();
    private final TextField factureNoText = new TextField();
    private final Label factureNoLabel = new Label("Numero de la Facture: ");
    private final ArrayList<Label> examLabels = new ArrayList<>();
    private final ArrayList<Label> surgeryLabels = new ArrayList<>();
    private final ArrayList<CheckBox> examChecks = new ArrayList<>();
    private final ArrayList<CheckBox> surgeryChecks = new ArrayList<>();
    private final DatePicker datepicker = new DatePicker();

    private boolean goOn = true;
    private String consommablePrice = "";
    private ExMain mainApp;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter MONTH_YEAR_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM");

    public void setMain(ExMain m) {
        this.mainApp = m;
    }

    public ArrayList<Label> getExamLabels() {
        return this.examLabels;
    }

    public ArrayList<Label> getSurgeryLabels() {
        return this.surgeryLabels;
    }

    public void initialize() {
        BooleanBinding patientIdFactureEmpty = this.patientIdText.textProperty().isEmpty()
                .or(this.factureNoText.textProperty().isEmpty());
        this.register.disableProperty().bind(patientIdFactureEmpty);

        this.configureDatePicker();
        this.populateMainGrid();
        this.bindChecks();
        this.addEventOnExamChecks();
        this.addEventOnSurgeryChecks();

        UnaryOperator<Change> numericFilter = change -> {
            String text = change.getText();
            return text.matches("\\+?[0-9]*") ? change : null;
        };

        this.patientIdText.setTextFormatter(new TextFormatter<>(numericFilter));
        this.factureNoText.setTextFormatter(new TextFormatter<>(numericFilter));

        this.patientIdText.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.DOWN) {
                this.factureNoText.requestFocus();
            }
        });
    }

    private void configureDatePicker() {
        this.datepicker.setConverter(new StringConverter<LocalDate>() {
            @Override
            public String toString(LocalDate date) {
                return (date != null) ? DATE_FORMATTER.format(date) : "";
            }

            @Override
            public LocalDate fromString(String string) {
                return (string != null && !string.isBlank()) ? LocalDate.parse(string, DATE_FORMATTER) : null;
            }
        });

        this.datepicker.setDayCellFactory(param -> new DateCell() {
            @Override
            public void updateItem(LocalDate localDate, boolean empty) {
                super.updateItem(localDate, empty);
                this.setDisable(empty || localDate.isAfter(LocalDate.now()));
            }
        });

        this.datepicker.setValue(LocalDate.now());
    }

    public String getExams() {
        List<String> selected = new ArrayList<>();
        for (CheckBox cb : this.examChecks) {
            if (cb.isSelected()) {
                selected.add(cb.getText().trim());
            }
        }
        return String.join("/", selected);
    }

    public String getSurgeries() {
        List<String> selected = new ArrayList<>();
        for (CheckBox cb : this.surgeryChecks) {
            if (cb.isSelected()) {
                selected.add(cb.getText().trim());
            }
        }
        return String.join("/", selected);
    }

    public boolean isThereExam() {
        return this.examChecks.stream().anyMatch(CheckBox::isSelected);
    }

    public boolean isThereSurgery() {
        return this.surgeryChecks.stream().anyMatch(CheckBox::isSelected);
    }

    public void emptyRegister() {
        for (CheckBox cb : this.examChecks) {
            cb.setSelected(false);
        }
        for (CheckBox cb : this.surgeryChecks) {
            cb.setSelected(false);
        }

        this.patientIdText.setText("");
        this.factureNoText.setText("");
        this.datepicker.setValue(LocalDate.now());
        this.datepicker.getEditor().setText(LocalDate.now().format(DATE_FORMATTER));
    }

    @FXML
    public void registerExam() {
        this.goOn = true;
        this.consommablePrice = "";

        if (!this.isThereExam() && !this.isThereSurgery()) {
            Tools.showEphemereText("Aucun examen ni operation a enregistrer");
            this.emptyRegister();
            return;
        }

        String surgeries = this.getSurgeries();
        if (!surgeries.isBlank()) {
            String[] surgeryList = surgeries.split("/");
            this.createConsommableGridPane(surgeryList);
            if (!this.goOn) {
                return;
            }
        }

        String today = LocalDate.now().format(DATE_FORMATTER);
        LocalDate selectedDate = (this.datepicker.getValue() != null) ? this.datepicker.getValue() : LocalDate.now();
        String monthYear = selectedDate.format(MONTH_YEAR_FORMATTER);
        String formattedDate = selectedDate.format(DATE_FORMATTER);

        String sql = "INSERT INTO register(patientId, exams, surgery, doctor, monthYear, date, nofacture, registerDate, consommable) " +
                     "VALUES (?,?,?,?,?,?,?,?,?)";

        try (Connection conn = Tools.getConnected();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, this.patientIdText.getText().trim());
            ps.setString(2, this.getExams());
            ps.setString(3, surgeries);
            ps.setString(4, this.mainApp.getPseudo());
            ps.setString(5, monthYear);
            ps.setString(6, formattedDate);
            ps.setString(7, this.factureNoText.getText().trim());
            ps.setString(8, today);
            ps.setString(9, this.consommablePrice);

            ps.executeUpdate();
            this.consommablePrice = "";

            Tools.showEphemereText("Exams registered.");
            this.emptyRegister();
            this.mainApp.getAppHomeController().sumUp();
            this.mainApp.getAppHomeController().giveTodayStatics();
            this.patientIdText.requestFocus();

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public void populateMainGrid() {
        this.clearGridPane(this.mainGrid);
        Dimension size = Toolkit.getDefaultToolkit().getScreenSize();
        double height = size.getHeight();
        this.getExamSurgeryChecksAndLabels();

        int length = this.examChecks.size() + this.surgeryChecks.size() + 4;
        double restr = height / (double) length;
        this.mainGrid.setVgap(restr / 5.0D);

        this.mainGrid.addRow(0, this.patientIdLabel, this.patientIdText);
        this.mainGrid.addRow(1, this.factureNoLabel, this.factureNoText);
        this.mainGrid.addRow(2, new Label(""), new Label());
        int index = 3;

        for (int i = 0; i < this.examChecks.size(); ++i) {
            Label title = (i == 0) ? new Label("Exams") : new Label();
            this.mainGrid.addRow(index++, title, this.examChecks.get(i));
        }

        this.mainGrid.addRow(index++, new Label(), new Label());

        for (int i = 0; i < this.surgeryChecks.size(); ++i) {
            Label title = (i == 0) ? new Label("Surgeries") : new Label();
            this.mainGrid.addRow(index++, title, this.surgeryChecks.get(i));
        }

        this.mainGrid.addRow(index++, new Label(), new Label());
        this.mainGrid.addRow(index, new Label("Date of the exam: "), this.datepicker);
        this.datepicker.setValue(LocalDate.now());
    }

    public void clearGridPane(GridPane grid) {
        grid.getChildren().clear();
        grid.getRowConstraints().clear();
    }

    public void getExamSurgeryChecksAndLabels() {
        this.clearArrays();
        String exSql = "SELECT exam, shown FROM exams";
        String surSql = "SELECT surgery, shown FROM surgeries";

        try (Connection conn = Tools.getConnected();
             Statement stm = conn.createStatement()) {

            try (ResultSet rst = stm.executeQuery(exSql)) {
                while (rst.next()) {
                    if (rst.getBoolean("shown")) {
                        String examName = rst.getString("exam");
                        this.examChecks.add(new CheckBox(examName));
                        this.examLabels.add(new Label(examName));
                    }
                }
            }

            try (ResultSet rst = stm.executeQuery(surSql)) {
                while (rst.next()) {
                    if (rst.getBoolean("shown")) {
                        String surgeryName = rst.getString("surgery");
                        this.surgeryChecks.add(new CheckBox(surgeryName));
                        this.surgeryLabels.add(new Label(surgeryName));
                    }
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public void clearArrays() {
        this.examChecks.clear();
        this.surgeryChecks.clear();
        this.examLabels.clear();
        this.surgeryLabels.clear();
    }

    public void addEventOnExamChecks() {
        for (int i = 0; i < this.examChecks.size(); ++i) {
            CheckBox check = this.examChecks.get(i);
            String label = this.examLabels.get(i).getText();
            check.setOnAction(e -> {
                if (check.isSelected()) {
                    String id = this.patientIdText.getText().trim();
                    String facture = this.factureNoText.getText().trim();
                    this.checkForTheSameExam(id, label, check, facture);
                } else {
                    System.out.println(label + " is unchecked");
                }
            });
        }
    }

    public void addEventOnSurgeryChecks() {
        for (int i = 0; i < this.surgeryChecks.size(); ++i) {
            CheckBox check = this.surgeryChecks.get(i);
            String label = this.surgeryLabels.get(i).getText();
            check.setOnAction(e -> {
                if (check.isSelected()) {
                    String id = this.patientIdText.getText().trim();
                    String facture = this.factureNoText.getText().trim();
                    this.checkForTheSameSurgery(id, label, check, facture);
                }
            });
        }
    }

    public void bindChecks() {
        BooleanBinding patientIdFactureEmpty = this.patientIdText.textProperty().isEmpty()
                .or(this.factureNoText.textProperty().isEmpty());

        for (CheckBox cb : this.examChecks) {
            cb.disableProperty().bind(patientIdFactureEmpty);
        }
        for (CheckBox cb : this.surgeryChecks) {
            cb.disableProperty().bind(patientIdFactureEmpty);
        }
    }

    public void checkForTheSameExam(String id, String exam, CheckBox check, String facture) {
        String sql = "SELECT date, nofacture FROM register " +
                     "WHERE patientId = ? AND exams LIKE ? " +
                     "ORDER BY monthYear DESC, date DESC LIMIT 1";

        String noFacture = null;
        String message = null;

        try (Connection conn = Tools.getConnected();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, id);
            pstmt.setString(2, "%" + exam + "%");

            try (ResultSet rst = pstmt.executeQuery()) {
                if (rst.next()) {
                    String examDate = rst.getString("date");
                    noFacture = rst.getString("nofacture");
                    message = "Cet examen a été enregistré pour le même patient le " + examDate +
                              "\nVoulez-vous l'enregistrer encore?";
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        if (message != null) {
            if (Objects.equals(noFacture, facture)) {
                message = "L'examen avec le meme nom et numero de facture existe deja";
                this.alertExistingExam(message, check, "error");
            } else {
                this.alertExistingExam(message, check, "confirmation");
            }
        }
    }

    public void checkForTheSameSurgery(String id, String surgery, CheckBox check, String facture) {
        String sql = "SELECT date, nofacture FROM register " +
                     "WHERE patientId = ? AND surgery LIKE ? " +
                     "ORDER BY monthYear DESC, date DESC LIMIT 1";

        String noFacture = null;
        String message = null;

        try (Connection conn = Tools.getConnected();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, id);
            pstmt.setString(2, "%" + surgery + "%");

            try (ResultSet rst = pstmt.executeQuery()) {
                if (rst.next()) {
                    String surgeryDate = rst.getString("date");
                    noFacture = rst.getString("nofacture");
                    message = "Cet acte a été dernièrement enregistré pour le même patient le " + surgeryDate +
                              "\nVoulez-vous l'enregistrer encore?";
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        if (message != null) {
            if (Objects.equals(noFacture, facture)) {
                message = "L'acte pour le meme patient avec le meme numero de facture existe deja";
                this.alertExistingExam(message, check, "error");
            } else {
                this.alertExistingExam(message, check, "confirmation");
            }
        }
    }

    public void alertExistingExam(String message, CheckBox check, String type) {
        AlertType alertType = "error".equalsIgnoreCase(type)
                ? AlertType.ERROR
                : AlertType.CONFIRMATION;

        Alert alert = new Alert(alertType);
        alert.setTitle("CONFIRMER LE RE-ENREGISTREMENT");
        alert.setHeaderText("ALERT MESSAGE");
        alert.setContentText(message);

        if (alertType == AlertType.CONFIRMATION) {
            Optional<ButtonType> feedback = alert.showAndWait();
            if (feedback.orElse(ButtonType.CANCEL) != ButtonType.OK) {
                check.setSelected(false);
            }
        } else {
            check.setSelected(false);
            alert.showAndWait();
        }
    }

    public void alertConsommableNotFilled(String message) {
        Alert alert = new Alert(AlertType.ERROR);
        alert.setHeaderText("ALERT MESSAGE");
        alert.setContentText(message);
        alert.setTitle("ERREUR DE REMPLISSAGE");
        alert.showAndWait();
    }

    public void createConsommableGridPane(String[] surgeryList) {
        GridPane consGrid = new GridPane();
        Button addButton = new Button("Save");
        Button cancelButton = new Button("Cancel");
        ArrayList<Label> consLabel = new ArrayList<>();
        ArrayList<TextField> consText = new ArrayList<>();

        consGrid.setVgap(10.0D);
        consGrid.setPadding(new Insets(10.0D));

        for (String surgery : surgeryList) {
            consLabel.add(new Label(surgery));
            consText.add(new TextField());
        }

        ColumnConstraints col = new ColumnConstraints(190.0D);
        consGrid.getColumnConstraints().addAll(col, col);

        for (int i = 0; i < consLabel.size(); ++i) {
            consGrid.addRow(i, consLabel.get(i), consText.get(i));
        }

        Node[] textNodes = consText.toArray(new Node[0]);
        Tools.addNavigation(textNodes);

        consGrid.addRow(consLabel.size(), addButton, cancelButton);
        consGrid.setPrefWidth(400.0D);

        Scene scene = new Scene(consGrid);
        Stage stage = new Stage();
        stage.setScene(scene);
        stage.setTitle("Specifiez le prix de consommable pour chaque operation");
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.initOwner(this.mainApp.getStagePrincipale());

        this.goOn = false;

        addButton.setOnAction(e -> {
            if (this.isAllConsommableFilled(consText)) {
                this.consommablePrice = this.getConsommablePrices(consText);
                this.goOn = true;
                stage.close();
            } else {
                this.alertConsommableNotFilled("Fill all the consommable prices fields");
            }
        });

        cancelButton.setOnAction(e -> {
            this.goOn = false;
            stage.close();
        });

        stage.showAndWait();
    }

    public boolean isAllConsommableFilled(ArrayList<TextField> array) {
        for (TextField tf : array) {
            if (tf.getText().isBlank()) {
                return false;
            }
        }
        return true;
    }

    public String getConsommablePrices(ArrayList<TextField> array) {
        List<String> prices = new ArrayList<>();
        for (TextField tf : array) {
            String price = this.removeSpaceAndDot(tf.getText().trim());
            prices.add(price);
        }
        return String.join("/", prices);
    }

    public String removeSpaceAndDot(String str) {
        if (str == null) {
            return null;
        }
        return str.replaceAll("[.\\s]", "");
    }
}


