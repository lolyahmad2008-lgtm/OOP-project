package gui;

import app.DataManager;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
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
import wellbeing.InvalidInputException;
import wellbeing.Mood;
import wellbeing.MoodEntry;
import wellbeing.SleepRecord;

public class WellbeingPage implements Refreshable {
    private final DataManager data = DataManager.getInstance();
    private final Runnable onChange;
    private final TextField hours = new TextField();
    private final ComboBox<Integer> quality = new ComboBox<>(FXCollections.observableArrayList(1, 2, 3, 4, 5));
    private final DatePicker sleepDate = new DatePicker(LocalDate.now());
    private final ComboBox<Mood> mood = new ComboBox<>(FXCollections.observableArrayList(Mood.values()));
    private final TextField note = new TextField();
    private final Label tip = new Label();
    private final ListView<String> history = new ListView<>();
    private final VBox view;

    public WellbeingPage(Runnable onChange) {
        this.onChange = onChange;
        quality.setValue(3);
        mood.setValue(Mood.NEUTRAL);
        hours.setPromptText("e.g. 7.5");
        note.setPromptText("optional, max 200 characters");

        GridPane sleepForm = Forms.grid();
        sleepForm.addRow(0, new Label("Hours slept:"), hours);
        sleepForm.addRow(1, new Label("Quality (1-5):"), quality);
        sleepForm.addRow(2, new Label("Night of:"), sleepDate);
        Button addSleep = new Button("Log sleep");
        addSleep.setOnAction(e -> addSleep());

        GridPane moodForm = Forms.grid();
        moodForm.addRow(0, new Label("Mood:"), mood);
        moodForm.addRow(1, new Label("Note:"), note);
        Button addMood = new Button("Log mood");
        addMood.setOnAction(e -> addMood());

        VBox sleepBox = Forms.section("Sleep", sleepForm, addSleep);
        VBox moodBox = Forms.section("Mood (today)", moodForm, addMood);
        HBox.setHgrow(sleepBox, Priority.ALWAYS);
        HBox.setHgrow(moodBox, Priority.ALWAYS);

        tip.setWrapText(true);
        tip.setStyle("-fx-font-style: italic;");
        VBox historyBox = Forms.section("Last 7 days", tip, history);
        VBox.setVgrow(historyBox, Priority.ALWAYS);
        VBox.setVgrow(history, Priority.ALWAYS);

        view = Forms.page(new HBox(12, sleepBox, moodBox), historyBox);
    }

    private void addSleep() {
        try {
            double h = Forms.readDouble(hours, "Hours slept", 0, 24);
            LocalDate day = sleepDate.getValue() == null ? LocalDate.now() : sleepDate.getValue();
            SleepRecord record = new SleepRecord(day, h, quality.getValue());
            data.addSleep(record);
            tip.setText("Tip: " + record.getTip());
            hours.clear();
            sleepDate.setValue(LocalDate.now());
            onChange.run();
        } catch (InvalidInputException | IllegalArgumentException e) {
            WellnessApp.showError(e.getMessage());
        }
    }

    private void addMood() {
        try {
            MoodEntry entry = new MoodEntry(LocalDate.now(), mood.getValue(), note.getText());
            data.addMood(entry);
            tip.setText("Tip: " + entry.getMood().getTip());
            note.clear();
            onChange.run();
        } catch (InvalidInputException e) {
            WellnessApp.showError(e.getMessage());
        }
    }

    @Override
    public Parent getView() {
        return view;
    }

    @Override
    public void refresh() {
        List<String> lines = new ArrayList<>();
        data.getSleepThisWeek().forEach(s -> lines.add(s.getSummary()));
        data.getMoodsThisWeek().forEach(m -> lines.add(m.getSummary()));
        lines.sort((a, b) -> b.substring(b.indexOf(" on ") + 4).compareTo(a.substring(a.indexOf(" on ") + 4)));
        history.getItems().setAll(lines);
    }
}
