package gui;

import activities.Activity;
import activities.ActivityIntensity;
import activities.ActivityTracker;
import activities.Cycling;
import activities.Running;
import activities.StrengthTraining;
import activities.Swimming;
import activities.Walking;
import app.DataManager;
import java.time.LocalDate;
import javafx.collections.FXCollections;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class ActivityPage implements Refreshable {
    private static final String[] TYPES = {"Running", "Walking", "Cycling", "Swimming", "Strength Training"};

    private final DataManager data = DataManager.getInstance();
    private final Runnable onChange;
    private final ComboBox<String> type = new ComboBox<>(FXCollections.observableArrayList(TYPES));
    private final TextField minutes = new TextField();
    private final DatePicker date = new DatePicker(LocalDate.now());
    private final TextField distance = new TextField();
    private final ComboBox<ActivityIntensity> intensity =
            new ComboBox<>(FXCollections.observableArrayList(ActivityIntensity.values()));
    private final Label distanceLabel = new Label("Distance (km):");
    private final Label intensityLabel = new Label("Intensity:");
    private final ListView<Activity> list = new ListView<>();
    private final Label totals = new Label();
    private final VBox view;

    public ActivityPage(Runnable onChange) {
        this.onChange = onChange;
        type.setValue(TYPES[0]);
        intensity.setValue(ActivityIntensity.MODERATE);
        type.setOnAction(e -> updateFields());
        updateFields();

        GridPane form = Forms.grid();
        form.addRow(0, new Label("Activity:"), type);
        form.addRow(1, new Label("Duration (min):"), minutes);
        form.addRow(2, new Label("Date:"), date);
        form.addRow(3, distanceLabel, distance);
        form.addRow(4, intensityLabel, intensity);
        Button add = new Button("Add activity");
        add.setDefaultButton(true);
        add.setOnAction(e -> addActivity());

        Button remove = new Button("Remove selected");
        remove.setOnAction(e -> {
            Activity selected = list.getSelectionModel().getSelectedItem();
            if (selected != null) {
                data.getActivityTracker().removeActivity(selected.getActivityId());
                onChange.run();
            }
        });
        VBox.setVgrow(list, Priority.ALWAYS);

        VBox logSection = Forms.section("Your activities", totals, list, new HBox(remove));
        VBox.setVgrow(logSection, Priority.ALWAYS);
        view = Forms.page(Forms.section("Log an activity", form, add), logSection);
    }

    private void updateFields() {
        boolean byDistance = type.getSelectionModel().getSelectedIndex() <= 2;
        distance.setDisable(!byDistance);
        distanceLabel.setDisable(!byDistance);
        intensity.setDisable(byDistance);
        intensityLabel.setDisable(byDistance);
    }

    private void addActivity() {
        try {
            int mins = Forms.readInt(minutes, "Duration", 1, 1440);
            LocalDate day = date.getValue() == null ? LocalDate.now() : date.getValue();
            Activity activity;
            switch (type.getSelectionModel().getSelectedIndex()) {
                case 0:
                    activity = new Running(mins, Forms.readDouble(distance, "Distance", 0.01, 1000), day);
                    break;
                case 1:
                    activity = new Walking(mins, Forms.readDouble(distance, "Distance", 0.01, 1000), day);
                    break;
                case 2:
                    activity = new Cycling(mins, Forms.readDouble(distance, "Distance", 0.01, 1000), day);
                    break;
                case 3:
                    activity = new Swimming(mins, intensity.getValue(), day);
                    break;
                default:
                    activity = new StrengthTraining(mins, intensity.getValue(), day);
                    break;
            }
            data.addActivity(activity);
            minutes.clear();
            distance.clear();
            date.setValue(LocalDate.now());
            onChange.run();
        } catch (IllegalArgumentException e) {
            WellnessApp.showError(e.getMessage());
        }
    }

    @Override
    public Parent getView() {
        return view;
    }

    @Override
    public void refresh() {
        ActivityTracker tracker = data.getActivityTracker();
        list.getItems().setAll(tracker.getAllActivities());
        list.getItems().sort((a, b) -> b.getDate().compareTo(a.getDate()));
        list.setCellFactory(v -> new javafx.scene.control.ListCell<Activity>() {
            @Override
            protected void updateItem(Activity a, boolean empty) {
                super.updateItem(a, empty);
                setText(empty || a == null ? null
                        : String.format("%s  ->  %.0f kcal", a, a.calculateCalories(tracker.getUser())));
            }
        });
        totals.setText(String.format("This week: %d of %d min  |  %.0f kcal burned",
                tracker.getMinutesThisWeek(), tracker.getWeeklyGoalMinutes(), data.getCaloriesBurnedThisWeek()));
    }
}
