package nutrition;

import java.util.ArrayList;
import java.util.List;
import model.Gender;
import model.Trackable;
import model.UnitSystem;
import model.User;
import wellbeing.Reminder;

/** Stand-alone test of the nutrition package. Run: java -cp out nutrition.NutritionTest */
public class NutritionTest {
    private static int passed = 0;
    private static int failed = 0;

    private static void check(String what, boolean ok) {
        if (ok) passed++; else failed++;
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
        for (MealType t : MealType.values()) shares += t.getCalorieShare();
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
        for (Trackable t : trackables) avg += t.getScore();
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
        if (failed > 0) System.exit(1);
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
