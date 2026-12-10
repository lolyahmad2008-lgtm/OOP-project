package gui;

import app.DataManager;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import model.Gender;
import model.UnitSystem;
import model.User;

public class ProfileForm {
    private final VBox view;

    public ProfileForm(Runnable onCreated) {
        TextField name = new TextField();
        TextField age = new TextField();
        ComboBox<Gender> gender = new ComboBox<>(FXCollections.observableArrayList(Gender.values()));
        gender.setValue(Gender.FEMALE);
        ComboBox<UnitSystem> units = new ComboBox<>(FXCollections.observableArrayList(UnitSystem.values()));
        units.setValue(UnitSystem.METRIC);
        TextField weight = new TextField();
        TextField height = new TextField();
        TextField goal = new TextField("Stay healthy");
        Label weightLabel = new Label("Weight (kg):");
        Label heightLabel = new Label("Height (cm):");
        units.setOnAction(e -> {
            weightLabel.setText("Weight (" + units.getValue().getWeightUnit() + "):");
            heightLabel.setText("Height (" + units.getValue().getHeightUnit() + "):");
        });

        GridPane grid = Forms.grid();
        grid.addRow(0, new Label("Name:"), name);
        grid.addRow(1, new Label("Age:"), age);
        grid.addRow(2, new Label("Gender:"), gender);
        grid.addRow(3, new Label("Units:"), units);
        grid.addRow(4, weightLabel, weight);
        grid.addRow(5, heightLabel, height);
        grid.addRow(6, new Label("Your goal:"), goal);

        Button create = new Button("Create profile");
        create.setDefaultButton(true);
        create.setOnAction(e -> {
            try {
                if (name.getText().isBlank()) {
                    throw new IllegalArgumentException("Please enter your name.");
                }
                User user = new User(name.getText().trim(), Forms.readInt(age, "Age", 1, 120),
                        gender.getValue(), units.getValue(),
                        Forms.readDouble(weight, "Weight", 1, 1000),
                        Forms.readDouble(height, "Height", 1, 300),
                        goal.getText().trim());
                DataManager.getInstance().createProfile(user);
                onCreated.run();
            } catch (IllegalArgumentException ex) {
                WellnessApp.showError(ex.getMessage());
            }
        });

        Label welcome = new Label("Welcome to WellnessHub! Let's create your profile.");
        welcome.setWrapText(true);
        view = Forms.page(Forms.section("New profile", welcome, grid, create));
        view.setPadding(new Insets(20));
    }

    public Parent getView() {
        return view;
    }
}
