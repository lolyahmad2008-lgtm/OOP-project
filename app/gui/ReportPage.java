package gui;

import app.WellnessReport;
import java.io.File;
import java.io.IOException;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

public class ReportPage implements Refreshable {
    private final Stage stage;
    private final ToggleButton daily = new ToggleButton("Daily report");
    private final ToggleButton weekly = new ToggleButton("Weekly report");
    private final TextArea text = new TextArea();
    private final VBox view;

    public ReportPage(Stage stage) {
        this.stage = stage;
        ToggleGroup group = new ToggleGroup();
        daily.setToggleGroup(group);
        weekly.setToggleGroup(group);
        daily.setSelected(true);
        group.selectedToggleProperty().addListener((obs, oldToggle, newToggle) -> {
            if (newToggle == null) {
                oldToggle.setSelected(true);
            }
            refresh();
        });

        Button save = new Button("Save to file...");
        save.setOnAction(e -> saveReport());

        text.setEditable(false);
        text.setStyle("-fx-font-family: 'monospace'; -fx-font-size: 13px;");
        VBox.setVgrow(text, Priority.ALWAYS);

        VBox box = Forms.section("Reports", new HBox(8, daily, weekly, save), text);
        VBox.setVgrow(box, Priority.ALWAYS);
        view = Forms.page(box);
    }

    private void saveReport() {
        WellnessReport report = new WellnessReport();
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save report");
        chooser.setInitialFileName(report.fileNameFor(daily.isSelected() ? "daily" : "weekly"));
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Text files", "*.txt"));
        File file = chooser.showSaveDialog(stage);
        if (file == null) {
            return;
        }
        try {
            WellnessReport.saveTo(file.getPath(), text.getText());
            WellnessApp.showInfo("Report saved to " + file.getName());
        } catch (IOException e) {
            WellnessApp.showError("Could not save the report: " + e.getMessage());
        }
    }

    @Override
    public Parent getView() {
        return view;
    }

    @Override
    public void refresh() {
        WellnessReport report = new WellnessReport();
        text.setText(daily.isSelected() ? report.dailyReport() : report.weeklyReport());
    }
}
