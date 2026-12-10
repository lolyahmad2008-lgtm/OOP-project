package gui;

import app.DataManager;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

public class WellnessApp extends Application {
    private final DataManager data = DataManager.getInstance();
    private final List<Refreshable> pages = new ArrayList<>();
    private final Label header = new Label();
    private Stage stage;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) {
        stage = primaryStage;
        stage.setTitle("WellnessHub");
        if (loadSavedData()) {
            showMainWindow();
        } else {
            stage.setScene(new Scene(new ProfileForm(this::profileCreated).getView(), 460, 420));
            stage.show();
        }
    }

    private boolean loadSavedData() {
        if (!data.dataFileExists()) {
            return false;
        }
        try {
            data.load();
            return true;
        } catch (IOException e) {
            File bad = new File(data.getDataFile() + ".bad");
            new File(data.getDataFile()).renameTo(bad);
            showError("The saved data could not be read (" + e.getMessage()
                    + ").\nIt was kept as " + bad.getName() + ". Please create a new profile.");
            return false;
        }
    }

    private void profileCreated() {
        save();
        showMainWindow();
    }

    private void showMainWindow() {
        pages.clear();
        DashboardPage dashboard = new DashboardPage(this::changed);
        ActivityPage activity = new ActivityPage(this::changed);
        FoodPage food = new FoodPage(this::changed);
        WellbeingPage wellbeing = new WellbeingPage(this::changed);
        ReportPage report = new ReportPage(stage);
        pages.add(dashboard);
        pages.add(activity);
        pages.add(food);
        pages.add(wellbeing);
        pages.add(report);

        TabPane tabs = new TabPane(
                tab("Dashboard", dashboard),
                tab("Activity", activity),
                tab("Food & Water", food),
                tab("Sleep & Mood", wellbeing),
                tab("Reports", report));
        tabs.getSelectionModel().selectedIndexProperty()
                .addListener((obs, oldIndex, newIndex) -> pages.get(newIndex.intValue()).refresh());

        header.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: white;");
        BorderPane top = new BorderPane(header);
        BorderPane.setMargin(header, new Insets(10, 16, 10, 16));
        top.setStyle("-fx-background-color: #2e7d6b;");
        BorderPane.setAlignment(header, javafx.geometry.Pos.CENTER_LEFT);

        BorderPane root = new BorderPane(tabs);
        root.setTop(top);
        refreshAll();

        stage.setScene(new Scene(root, 820, 640));
        stage.setOnCloseRequest(e -> save());
        stage.show();
    }

    private Tab tab(String title, Refreshable page) {
        Tab tab = new Tab(title, page.getView());
        tab.setClosable(false);
        return tab;
    }

    private void changed() {
        refreshAll();
        save();
    }

    private void refreshAll() {
        header.setText(String.format("WellnessHub  |  %s  |  Today's score %.0f/100",
                data.getUser().getName(), data.getDailyScore()));
        for (Refreshable page : pages) {
            page.refresh();
        }
    }

    private void save() {
        if (!data.hasProfile()) {
            return;
        }
        try {
            data.save();
        } catch (IOException e) {
            showError("Could not save your data: " + e.getMessage());
        }
    }

    static void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    static void showInfo(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message);
        alert.setHeaderText(null);
        alert.showAndWait();
    }
}
