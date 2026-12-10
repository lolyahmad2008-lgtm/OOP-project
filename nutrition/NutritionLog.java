package nutrition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import model.Gender;
import model.Trackable;
import model.UnitSystem;
import model.User;
import wellbeing.Reminder;

/** A day's meals, grouped by meal type, scored against a calorie target. */
public class NutritionLog implements Trackable, Reminder {
    /** A meal is flagged when it exceeds its usual share by more than this factor. */
    private static final double SHARE_WARNING_FACTOR = 1.5;
    /** Below this score the log asks the user for attention. */
    private static final double REMINDER_SCORE_LIMIT = 70;
    /** Multiplier on resting calories for a lightly active person. */
    private static final double LIGHT_ACTIVITY_FACTOR = 1.4;
    private static final double LB_TO_KG = 0.45359237;
    private static final double IN_TO_CM = 2.54;

    private final User user;                 // may be null when no user is attached
    private final double calorieTarget;
    private final Map<MealType, List<Meal>> meals = new EnumMap<>(MealType.class);

    /** Log for a user with an explicit calorie target. */
    public NutritionLog(User user, double calorieTarget) {
        if (calorieTarget <= 0)
            throw new IllegalArgumentException("Calorie target must be positive");
        this.user = user;
        this.calorieTarget = calorieTarget;
    }

    /** Log for a user; the target is estimated from the user's profile. */
    public NutritionLog(User user) {
        this(requireUser(user), estimateDailyCalories(user));
    }

    /** Log with no user attached (original constructor, kept so old code still works). */
    public NutritionLog(double calorieTarget) {
        this(null, calorieTarget);
    }

    private static User requireUser(User user) {
        if (user == null)
            throw new IllegalArgumentException("User cannot be null");
        return user;
    }

    /**
     * Rough daily calorie need (Mifflin-St Jeor resting rate x light activity).
     * Handles both unit systems of {@link User}.
     */
    public static double estimateDailyCalories(User user) {
        requireUser(user);
        boolean imperial = user.getUnits() == UnitSystem.POUNDS_INCHES;
        double kg = imperial ? user.getWeight() * LB_TO_KG : user.getWeight();
        double cm = imperial ? user.getHeight() * IN_TO_CM : user.getHeight();
        double genderOffset = user.getGender() == Gender.MALE ? 5 : -161;
        double resting = 10 * kg + 6.25 * cm - 5 * user.getAge() + genderOffset;
        return Math.max(1200, resting * LIGHT_ACTIVITY_FACTOR);
    }

    /** The user this log belongs to, or null if none was attached. */
    public User getUser() { return user; }

    public double getCalorieTarget() { return calorieTarget; }

    public void addMeal(Meal meal) {
        if (meal == null)
            throw new IllegalArgumentException("Meal cannot be null");
        meals.computeIfAbsent(meal.getType(), t -> new ArrayList<>()).add(meal);
    }

    /** Meals of one type, or an empty list if there are none. */
    public List<Meal> getMealsByType(MealType type) {
        List<Meal> list = meals.get(type);
        return list == null ? Collections.emptyList() : Collections.unmodifiableList(list);
    }

    public double getCaloriesByType(MealType type) {
        return getMealsByType(type).stream().mapToDouble(Meal::getTotalCalories).sum();
    }

    public double getTotalCalories() {
        return meals.values().stream()
                .flatMap(List::stream)
                .mapToDouble(Meal::getTotalCalories)
                .sum();
    }

    public double getTotalProtein() {
        return meals.values().stream()
                .flatMap(List::stream)
                .mapToDouble(Meal::getTotalProtein)
                .sum();
    }

    /** Messages for meal types far above their usual share of the daily target. */
    public List<String> getShareWarnings() {
        List<String> warnings = new ArrayList<>();
        for (MealType type : MealType.values()) {
            double usual = type.getCalorieShare() * calorieTarget;
            double actual = getCaloriesByType(type);
            if (actual > usual * SHARE_WARNING_FACTOR) {
                warnings.add(String.format("%s is high: %.0f kcal (usual about %.0f kcal)",
                        type.getDisplayName(), actual, usual));
            }
        }
        return warnings;
    }

    @Override
    public double getScore() {
        double ratio = getTotalCalories() / calorieTarget;
        if (ratio >= 0.9 && ratio <= 1.1) return 100;            // within 10% of target
        double distance = ratio < 0.9 ? 0.9 - ratio : ratio - 1.1;
        return Math.max(0, 100 - distance * 100);
    }

    @Override
    public String getSummary() {
        String owner = user == null ? "" : user.getName() + " - ";
        return String.format("%sNutrition: %.0f/%.0f kcal, protein %.0f g, score %.0f",
                owner, getTotalCalories(), calorieTarget, getTotalProtein(), getScore());
    }

    /** Reminder is shown when the day is far from target or a meal is too big. */
    @Override
    public boolean needsReminder() {
        return getScore() < REMINDER_SCORE_LIMIT || !getShareWarnings().isEmpty();
    }

    @Override
    public String getReminderMessage() {
        List<String> warnings = getShareWarnings();
        if (!warnings.isEmpty())
            return warnings.get(0);
        double total = getTotalCalories();
        if (total < calorieTarget)
            return String.format("You have eaten %.0f of %.0f kcal, add a balanced meal or snack.",
                    total, calorieTarget);
        return String.format("You are over your target (%.0f of %.0f kcal), go lighter on the next meal.",
                total, calorieTarget);
    }

    @Override
    public String toString() {
        return getSummary();
    }
}
