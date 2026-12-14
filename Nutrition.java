package nutrition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import model.Model.Gender;
import model.Model.Trackable;
import model.Model.UnitSystem;
import model.Model.User;
import wellbeing.Wellbeing.Reminder;

public final class Nutrition {
    private Nutrition() {
    }

    public static void main(String[] args) {
        NutritionTest.main(args);
    }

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

    /**
     * One food with its calories and protein. Immutable: all fields are final
     * and the class is final, so nobody can subclass it and change that.
     */
    public static final class FoodItem {
        private final String name;
        private final double calories;
        private final double proteinGrams;

        public FoodItem(String name, double calories, double proteinGrams) {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("Food name is required");
            }
            if (calories < 0 || proteinGrams < 0) {
                throw new IllegalArgumentException("Values cannot be negative");
            }
            this.name = name;
            this.calories = calories;
            this.proteinGrams = proteinGrams;
        }

        // Overloaded constructor: protein unknown
        public FoodItem(String name, double calories) {
            this(name, calories, 0);
        }

        public String getName() { return name; }
        public double getCalories() { return calories; }
        public double getProteinGrams() { return proteinGrams; }

        @Override
        public String toString() {
            return String.format("%s (%.0f kcal)", name, calories);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof FoodItem)) {
                return false;
            }
            FoodItem other = (FoodItem) o;
            return name.equalsIgnoreCase(other.name) && calories == other.calories;
        }

        @Override
        public int hashCode() {
            return Objects.hash(name.toLowerCase(), calories);
        }
    }

    /** A meal of one type that is composed of food items. */
    public static class Meal {
        private final MealType type;
        private final List<FoodItem> items = new ArrayList<>();

        public Meal(MealType type) {
            if (type == null) {
                throw new IllegalArgumentException("Meal type is required");
            }
            this.type = type;
        }

        public MealType getType() { return type; }

        /** Read-only view, so callers cannot change the meal behind its back. */
        public List<FoodItem> getItems() {
            return Collections.unmodifiableList(items);
        }

        public void addItem(FoodItem item) {
            if (item == null) {
                throw new IllegalArgumentException("Food item cannot be null");
            }
            items.add(item);
        }

        /** Removes one matching item; returns false if it was not in the meal. */
        public boolean removeItem(FoodItem item) {
            return items.remove(item);
        }

        public boolean isEmpty() {
            return items.isEmpty();
        }

        public double getTotalCalories() {
            return items.stream().mapToDouble(FoodItem::getCalories).sum();
        }

        public double getTotalProtein() {
            return items.stream().mapToDouble(FoodItem::getProteinGrams).sum();
        }

        @Override
        public String toString() {
            String list = items.isEmpty()
                    ? "(empty)"
                    : items.stream().map(FoodItem::toString).collect(Collectors.joining(", "));
            return String.format("%s: %s = %.0f kcal", type.getDisplayName(), list, getTotalCalories());
        }
    }

    /** Tracks glasses of water drunk against a daily target. */
    public static class WaterIntake implements Trackable, Reminder {
        private final int targetGlasses;
        private int glasses;

        public WaterIntake(int targetGlasses) {
            if (targetGlasses <= 0) {
                throw new IllegalArgumentException("Target glasses must be positive");
            }
            this.targetGlasses = targetGlasses;
        }

        public void addGlass() {
            glasses++;
        }

        // Overloaded: add several glasses at once
        public void addGlass(int count) {
            if (count <= 0) {
                throw new IllegalArgumentException("Glass count must be positive");
            }
            glasses += count;
        }

        public int getGlasses() { return glasses; }
        public int getTargetGlasses() { return targetGlasses; }

        public int getRemainingGlasses() {
            return Math.max(0, targetGlasses - glasses);
        }

        @Override
        public double getScore() {
            return Math.min(100.0, 100.0 * glasses / targetGlasses);
        }

        @Override
        public String getSummary() {
            int left = getRemainingGlasses();
            String status = left == 0 ? "goal reached" : left + " to go";
            return String.format("Water: %d/%d glasses (%s)", glasses, targetGlasses, status);
        }

        /** Reminder: only needed while the daily goal has not been reached. */
        @Override
        public boolean needsReminder() {
            return getRemainingGlasses() > 0;
        }

        @Override
        public String getReminderMessage() {
            int left = getRemainingGlasses();
            return left == 0
                    ? "Water goal reached, well done!"
                    : "Drink " + left + " more glass" + (left == 1 ? "" : "es") + " of water today.";
        }

        @Override
        public String toString() {
            return getSummary();
        }
    }

    /** A day's meals, grouped by meal type, scored against a calorie target. */
    public static class NutritionLog implements Trackable, Reminder {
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
            if (calorieTarget <= 0) {
                throw new IllegalArgumentException("Calorie target must be positive");
            }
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
            if (user == null) {
                throw new IllegalArgumentException("User cannot be null");
            }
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
            if (meal == null) {
                throw new IllegalArgumentException("Meal cannot be null");
            }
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
            if (ratio >= 0.9 && ratio <= 1.1) {
                return 100;
            }            // within 10% of target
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
            if (!warnings.isEmpty()) {
                return warnings.get(0);
            }
            double total = getTotalCalories();
            if (total < calorieTarget) {
                return String.format("You have eaten %.0f of %.0f kcal, add a balanced meal or snack.",
                        total, calorieTarget);
            }
            return String.format("You are over your target (%.0f of %.0f kcal), go lighter on the next meal.",
                    total, calorieTarget);
        }

        @Override
        public String toString() {
            return getSummary();
        }
    }

    /** Stand-alone test of the nutrition package. Run: java -cp out nutrition.NutritionTest */
    public static class NutritionTest {
        private static int passed = 0;
        private static int failed = 0;

        private static void check(String what, boolean ok) {
            if (ok) {
                passed++;
            } else {
                failed++;
            }
            System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        }

        /** True if running the code throws IllegalArgumentException. */
        private static boolean rejects(Runnable code) {
            try {
                code.run();
                return false;
            } catch (IllegalArgumentException e) {
                return true;
            }
        }

        public static void main(String[] args) {
            System.out.println("--- FoodItem ---");
            FoodItem eggs = new FoodItem("Eggs", 150, 12);
            FoodItem bread = new FoodItem("Bread", 120);
            check("two-argument constructor sets protein to 0", bread.getProteinGrams() == 0);
            check("equals ignores name case", eggs.equals(new FoodItem("EGGS", 150, 5)));
            check("equal items have equal hash codes", eggs.hashCode() == new FoodItem("eggs", 150).hashCode());
            check("different calories are not equal", !eggs.equals(new FoodItem("Eggs", 200)));
            check("empty name rejected", rejects(() -> new FoodItem("  ", 100)));
            check("null name rejected", rejects(() -> new FoodItem(null, 100)));
            check("negative calories rejected", rejects(() -> new FoodItem("Rice", -1, 2)));
            check("negative protein rejected", rejects(() -> new FoodItem("Rice", 100, -2)));

            System.out.println("--- MealType ---");
            check("display name", MealType.BREAKFAST.getDisplayName().equals("Breakfast"));
            double shares = 0;
            for (MealType t : MealType.values()) {
                shares += t.getCalorieShare();
            }
            check("calorie shares add up to 1", Math.abs(shares - 1.0) < 1e-9);

            System.out.println("--- Meal ---");
            Meal breakfast = new Meal(MealType.BREAKFAST);
            check("new meal is empty", breakfast.isEmpty());
            breakfast.addItem(eggs);
            breakfast.addItem(bread);
            System.out.println(breakfast);
            check("total calories", breakfast.getTotalCalories() == 270);
            check("total protein", breakfast.getTotalProtein() == 12);
            check("toString format", breakfast.toString().equals("Breakfast: Eggs (150 kcal), Bread (120 kcal) = 270 kcal"));
            check("null item rejected", rejects(() -> breakfast.addItem(null)));
            check("removeItem finds the item", breakfast.removeItem(bread) && breakfast.getTotalCalories() == 150);
            check("removeItem on a missing item returns false", !breakfast.removeItem(bread));
            check("item list cannot be changed from outside", rejects2(breakfast));

            System.out.println("--- WaterIntake ---");
            WaterIntake water = new WaterIntake(8);
            water.addGlass();
            water.addGlass(5);
            System.out.println(water.getSummary());
            check("glasses counted", water.getGlasses() == 6);
            check("remaining glasses", water.getRemainingGlasses() == 2);
            check("summary text", water.getSummary().equals("Water: 6/8 glasses (2 to go)"));
            water.addGlass(5);
            check("remaining never below 0", water.getRemainingGlasses() == 0);
            check("score capped at 100", water.getScore() == 100);
            check("zero target rejected", rejects(() -> new WaterIntake(0)));
            check("zero count rejected", rejects(() -> water.addGlass(0)));
            check("negative count rejected", rejects(() -> water.addGlass(-2)));

            System.out.println("--- NutritionLog ---");
            NutritionLog log = new NutritionLog(2000);
            check("empty log has no meals of a type", log.getMealsByType(MealType.LUNCH).isEmpty());
            check("empty log scores 10", log.getScore() == 10);
            Meal lunch = new Meal(MealType.LUNCH);
            lunch.addItem(new FoodItem("Chicken", 700, 50));
            lunch.addItem(new FoodItem("Rice", 400, 8));
            Meal dinner = new Meal(MealType.DINNER);
            dinner.addItem(new FoodItem("Pasta", 500, 18));
            log.addMeal(breakfast);
            log.addMeal(lunch);
            log.addMeal(dinner);
            System.out.println(log.getSummary());
            check("total calories", log.getTotalCalories() == 1750);
            check("total protein", log.getTotalProtein() == 88);
            check("calories by type", log.getCaloriesByType(MealType.LUNCH) == 1100);
            check("meals by type", log.getMealsByType(MealType.DINNER).size() == 1);
            check("1750/2000 = 87.5% scores 97.5", Math.abs(log.getScore() - 97.5) < 1e-9);
            check("null meal rejected", rejects(() -> log.addMeal(null)));
            check("zero calorie target rejected", rejects(() -> new NutritionLog(0)));
            check("lunch is flagged as far above its share", log.getShareWarnings().size() == 1);
            System.out.println(log.getShareWarnings());

            NutritionLog onTarget = new NutritionLog(2000);
            Meal big = new Meal(MealType.DINNER);
            big.addItem(new FoodItem("Feast", 2000));
            onTarget.addMeal(big);
            check("exactly on target scores 100", onTarget.getScore() == 100);
            Meal extra = new Meal(MealType.SNACK);
            extra.addItem(new FoodItem("Cake", 700));
            onTarget.addMeal(extra);
            check("135% of target scores 75", Math.abs(onTarget.getScore() - 75) < 1e-9);

            System.out.println("--- Reminders ---");
            WaterIntake thirsty = new WaterIntake(8);
            thirsty.addGlass(7);
            check("water needs a reminder before the goal", thirsty.needsReminder());
            check("water reminder says 1 glass (singular)",
                    thirsty.getReminderMessage().equals("Drink 1 more glass of water today."));
            check("water reminder uses plural", new WaterIntake(8).getReminderMessage().equals("Drink 8 more glasses of water today."));
            thirsty.addGlass();
            check("water needs no reminder at goal", !thirsty.needsReminder());
            check("empty nutrition log needs a reminder", new NutritionLog(2000).needsReminder());
            NutritionLog balanced = new NutritionLog(2000);
            int[] kcal = {500, 700, 600, 200};
            for (MealType t : MealType.values()) {
                Meal m = new Meal(t);
                m.addItem(new FoodItem("Plate", kcal[t.ordinal()]));
                balanced.addMeal(m);
            }
            check("balanced on-target day needs no reminder", !balanced.needsReminder());
            check("one huge meal triggers a reminder", onTarget.needsReminder());
            NutritionLog lowDay = new NutritionLog(2000);
            check("under-eating message", lowDay.getReminderMessage().startsWith("You have eaten 0 of 2000 kcal"));
            check("share warning is shown first", log.getReminderMessage().startsWith("Lunch is high"));

            System.out.println("--- Trackable / Reminder (polymorphism) ---");
            List<Trackable> trackables = new ArrayList<>();
            List<Reminder> reminders = new ArrayList<>();
            trackables.add(water);
            trackables.add(log);
            reminders.add(water);
            reminders.add(log);
            double avg = 0;
            for (Trackable t : trackables) {
                avg += t.getScore();
            }
            check("nutrition items work as Trackable", Math.abs(avg / 2 - (100 + 97.5) / 2) < 1e-9);
            Reminder.showAll(reminders);

            System.out.println("--- User integration ---");
            User sara = new User("Sara", 25, Gender.FEMALE, UnitSystem.METRIC, 60, 165);
            double saraTarget = NutritionLog.estimateDailyCalories(sara);
            check("estimated target for a 60 kg / 165 cm woman", Math.abs(saraTarget - 1883.35) < 0.01);
            NutritionLog saraLog = new NutritionLog(sara);
            check("log from user uses the estimate", saraLog.getCalorieTarget() == saraTarget);
            check("log keeps its user", saraLog.getUser() == sara);
            check("summary names the user", saraLog.getSummary().startsWith("Sara - Nutrition:"));
            check("old constructor has no user", new NutritionLog(2000).getUser() == null);
            User imperial = new User("Sam", 25, Gender.FEMALE, UnitSystem.POUNDS_INCHES, 60 / 0.45359237, 165 / 2.54);
            check("imperial units give the same estimate", Math.abs(NutritionLog.estimateDailyCalories(imperial) - saraTarget) < 0.01);
            User ali = new User("Ali", 25, Gender.MALE, UnitSystem.METRIC, 80, 180);
            check("male estimate for 80 kg / 180 cm", Math.abs(NutritionLog.estimateDailyCalories(ali) - 2527) < 0.01);
            check("null user rejected", rejects(() -> new NutritionLog((User) null)));
            check("explicit target for a user still validated", rejects(() -> new NutritionLog(sara, 0)));
            check("explicit target for a user is kept", new NutritionLog(sara, 2200).getCalorieTarget() == 2200);

            System.out.println();
            System.out.println(passed + " passed, " + failed + " failed");
            if (failed > 0) {
                System.exit(1);
            }
        }

        private static boolean rejects2(Meal meal) {
            try {
                meal.getItems().add(new FoodItem("Hack", 1));
                return false;
            } catch (UnsupportedOperationException e) {
                return true;
            }
        }
    }
}
