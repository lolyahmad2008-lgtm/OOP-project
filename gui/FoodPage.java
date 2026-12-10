package gui;

import app.DataManager;
import javafx.collections.FXCollections;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import nutrition.FoodItem;
import nutrition.Meal;
import nutrition.MealType;
import nutrition.NutritionLog;
import nutrition.WaterIntake;

public class FoodPage implements Refreshable {
    private final DataManager data = DataManager.getInstance();
    private final Runnable onChange;
    private final ComboBox<MealType> mealType = new ComboBox<>(FXCollections.observableArrayList(MealType.values()));
    private final TextField foodName = new TextField();
    private final TextField calories = new TextField();
    private final TextField protein = new TextField();
    private final ListView<FoodItem> draft = new ListView<>();
    private final ListView<Meal> meals = new ListView<>();
    private final Label nutritionSummary = new Label();
    private final Label warnings = new Label();
    private final Label waterLabel = new Label();
    private final ProgressBar waterBar = new ProgressBar();
    private final VBox view;

    public FoodPage(Runnable onChange) {
        this.onChange = onChange;
        mealType.setValue(MealType.BREAKFAST);
        mealType.setConverter(new StringConverter<MealType>() {
            @Override
            public String toString(MealType type) {
                return type == null ? "" : type.getDisplayName();
            }

            @Override
            public MealType fromString(String text) {
                return null;
            }
        });
        foodName.setPromptText("e.g. Eggs");
        calories.setPromptText("kcal");
        protein.setPromptText("g (optional)");

        GridPane form = Forms.grid();
        form.addRow(0, new Label("Meal:"), mealType);
        form.addRow(1, new Label("Food:"), foodName);
        form.addRow(2, new Label("Calories:"), calories);
        form.addRow(3, new Label("Protein:"), protein);
        Button addFood = new Button("Add food to meal");
        addFood.setDefaultButton(true);
        addFood.setOnAction(e -> addFood());
        Button saveMeal = new Button("Save meal");
        saveMeal.setOnAction(e -> saveMeal());
        Button clear = new Button("Clear");
        clear.setOnAction(e -> draft.getItems().clear());
        draft.setPrefHeight(110);

        VBox mealForm = Forms.section("Add a meal", form, new HBox(8, addFood, saveMeal, clear),
                new Label("Foods in this meal:"), draft);

        Button oneGlass = new Button("+1 glass");
        oneGlass.setOnAction(e -> addWater(1));
        Button twoGlasses = new Button("+2 glasses");
        twoGlasses.setOnAction(e -> addWater(2));
        waterBar.setPrefWidth(220);
        VBox water = Forms.section("Water today", waterLabel, waterBar, new HBox(8, oneGlass, twoGlasses));

        warnings.setStyle("-fx-text-fill: #c0392b;");
        warnings.setWrapText(true);
        meals.setPrefHeight(140);
        VBox today = Forms.section("Today's food", nutritionSummary, warnings, meals);
        VBox.setVgrow(today, Priority.ALWAYS);
        VBox.setVgrow(meals, Priority.ALWAYS);

        HBox top = new HBox(12, mealForm, water);
        HBox.setHgrow(mealForm, Priority.ALWAYS);
        view = Forms.page(top, today);
    }

    private void addFood() {
        try {
            String name = foodName.getText().trim();
            if (name.isEmpty()) {
                throw new IllegalArgumentException("Please enter the food name.");
            }
            double kcal = Forms.readDouble(calories, "Calories", 0, 10000);
            double grams = protein.getText().isBlank() ? 0 : Forms.readDouble(protein, "Protein", 0, 1000);
            draft.getItems().add(new FoodItem(name, kcal, grams));
            foodName.clear();
            calories.clear();
            protein.clear();
            foodName.requestFocus();
        } catch (IllegalArgumentException e) {
            WellnessApp.showError(e.getMessage());
        }
    }

    private void saveMeal() {
        if (draft.getItems().isEmpty()) {
            WellnessApp.showError("Add at least one food to the meal first.");
            return;
        }
        Meal meal = new Meal(mealType.getValue());
        for (FoodItem item : draft.getItems()) {
            meal.addItem(item);
        }
        data.addMeal(meal);
        draft.getItems().clear();
        onChange.run();
    }

    private void addWater(int glasses) {
        data.addWater(glasses);
        onChange.run();
    }

    @Override
    public Parent getView() {
        return view;
    }

    @Override
    public void refresh() {
        NutritionLog log = data.getNutritionLog();
        meals.getItems().clear();
        for (MealType type : MealType.values()) {
            meals.getItems().addAll(log.getMealsByType(type));
        }
        nutritionSummary.setText(String.format("%.0f of %.0f kcal eaten  |  protein %.0f g  |  score %.0f",
                log.getTotalCalories(), log.getCalorieTarget(), log.getTotalProtein(), log.getScore()));
        warnings.setText(String.join("\n", log.getShareWarnings()));

        WaterIntake water = data.getWaterIntake();
        waterLabel.setText(water.getSummary());
        waterBar.setProgress(water.getScore() / 100);
    }
}
