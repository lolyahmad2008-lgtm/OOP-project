package gui;

import app.DataManager;
import app.Goal;
import app.WellnessReport;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import model.User;

public class DashboardPage implements Refreshable {
    private final DataManager data = DataManager.getInstance();
    private final Runnable onChange;
    private final Label profile = new Label();
    private final Label dailyScore = new Label();
    private final Label weeklyScore = new Label();
    private final GridPane goalGrid = Forms.grid();
    private final VBox reminders = new VBox(4);
    private final ScrollPane view;

    public DashboardPage(Runnable onChange) {
        this.onChange = onChange;
        profile.setWrapText(true);

        VBox daily = scoreBox("Today", dailyScore);
        VBox weekly = scoreBox("This week", weeklyScore);
        HBox scores = new HBox(12, daily, weekly);

        VBox page = Forms.page(
                Forms.section("Profile", profile),
                scores,
                Forms.section("Goals (least progress first)", goalGrid),
                Forms.section("Reminders", reminders));
        view = new ScrollPane(page);
        view.setFitToWidth(true);
    }

    private VBox scoreBox(String title, Label value) {
        value.setStyle("-fx-font-size: 30px; -fx-font-weight: bold;");
        VBox box = Forms.section(title + "'s wellness score", value);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setPrefWidth(380);
        return box;
    }

    @Override
    public Parent getView() {
        return view;
    }

    @Override
    public void refresh() {
        User user = data.getUser();
        profile.setText(String.format("%s, %d years | %.1f %s, %.1f %s | BMI %.1f (%s) | Goal: %s",
                user.getName(), user.getAge(),
                user.getWeight(), user.getUnits().getWeightUnit(),
                user.getHeight(), user.getUnits().getHeightUnit(),
                user.getBMI(), user.getBMICategory(), user.getGoal()));

        showScore(dailyScore, data.getDailyScore());
        showScore(weeklyScore, data.getWeeklyScore());

        goalGrid.getChildren().clear();
        int row = 0;
        for (Goal goal : data.getGoals()) {
            ProgressBar bar = new ProgressBar(goal.getProgressPercent() / 100);
            bar.setPrefWidth(200);
            if (goal.isAchieved()) {
                bar.setStyle("-fx-accent: #2e9d4f;");
            }
            Label numbers = new Label(String.format("%.1f / %.1f %s%s", goal.getCurrent(), goal.getTarget(),
                    goal.getType().getUnit(), goal.isAchieved() ? "  - achieved!" : ""));
            TextField newTarget = new TextField();
            newTarget.setPromptText("new target");
            newTarget.setPrefWidth(90);
            Button set = new Button("Set");
            set.setOnAction(e -> {
                try {
                    data.setGoalTarget(goal.getType(), Forms.readDouble(newTarget, "Target", 1, 100000));
                    onChange.run();
                } catch (IllegalArgumentException ex) {
                    WellnessApp.showError(ex.getMessage());
                }
            });
            goalGrid.addRow(row++, new Label(goal.getType().getDisplayName()), bar, numbers, newTarget, set);
        }

        reminders.getChildren().clear();
        for (String message : data.getReminderMessages()) {
            Label label = new Label("•  " + message);
            label.setWrapText(true);
            reminders.getChildren().add(label);
        }
        if (reminders.getChildren().isEmpty()) {
            reminders.getChildren().add(new Label("Nothing to fix today - keep it up!"));
        }
    }

    private void showScore(Label label, double score) {
        String color = score >= 70 ? "#2e9d4f" : score >= 50 ? "#d08a00" : "#c0392b";
        label.setText(String.format("%.0f / 100  (%s)", score, WellnessReport.rating(score)));
        label.setStyle("-fx-font-size: 26px; -fx-font-weight: bold; -fx-text-fill: " + color + ";");
    }
}
