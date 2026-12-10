package nutrition;

/** Kinds of meal, each with a display name and its usual share of daily calories. */
public enum MealType {
    BREAKFAST("Breakfast", 0.25),
    LUNCH("Lunch", 0.35),
    DINNER("Dinner", 0.30),
    SNACK("Snack", 0.10);

    private final String displayName;
    private final double calorieShare;

    MealType(String displayName, double calorieShare) {
        this.displayName = displayName;
        this.calorieShare = calorieShare;
    }

    public String getDisplayName() { return displayName; }
    public double getCalorieShare() { return calorieShare; }
}
