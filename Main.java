package app;

import activities.Activity;
import activities.ActivityIntensity;
import activities.Cycling;
import activities.Running;
import activities.StrengthTraining;
import activities.Swimming;
import activities.Walking;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Scanner;
import model.Gender;
import model.UnitSystem;
import model.User;
import nutrition.FoodItem;
import nutrition.Meal;
import nutrition.MealType;
import wellbeing.InvalidInputException;
import wellbeing.Mood;
import wellbeing.MoodEntry;
import wellbeing.SleepRecord;

public class Main {
    private static final Scanner input = new Scanner(System.in);
    private static final DataManager data = DataManager.getInstance();

    public static void main(String[] args) {
        if (args.length > 0) data.setDataFile(args[0]);
        System.out.println("*** Welcome to WellnessHub ***");
        try {
            startUp();
            int choice;
            do {
                printMenu();
                choice = readInt("Choose an option: ", 0, 10);
                switch (choice) {
                    case 1:  logActivity(); break;
                    case 2:  addMeal(); break;
                    case 3:  drinkWater(); break;
                    case 4:  logSleep(); break;
                    case 5:  logMood(); break;
                    case 6:  showReport(true); break;
                    case 7:  showReport(false); break;
                    case 8:  showGoals(); break;
                    case 9:  changeGoal(); break;
                    case 10: save(); break;
                    default: break;
                }
            } while (choice != 0);
            save();
            System.out.println("Goodbye, " + data.getUser().getName() + "!");
        } catch (InputEnded e) {
            System.out.println();
            if (data.hasProfile()) save();
            System.out.println("Input ended. Goodbye!");
        } finally {
            input.close();
        }
    }

    private static void printMenu() {
        System.out.printf("%n---- %s | today's score %.0f/100 ----%n",
                data.getUser().getName(), data.getDailyScore());
        System.out.println(" 1. Log an activity      6. Daily report");
        System.out.println(" 2. Add a meal           7. Weekly report");
        System.out.println(" 3. Drink water          8. View goals");
        System.out.println(" 4. Log sleep            9. Change a goal");
        System.out.println(" 5. Log mood            10. Save");
        System.out.println(" 0. Save and exit");
    }

    private static void startUp() {
        if (data.dataFileExists()) {
            try {
                data.load();
                System.out.println("Welcome back, " + data.getUser().getName() + "! Your data was loaded.");
                return;
            } catch (FileNotFoundException e) {
                System.out.println("Could not open " + data.getDataFile() + ".");
            } catch (IOException e) {
                System.out.println("The data file is damaged: " + e.getMessage());
                File bad = new File(data.getDataFile() + ".bad");
                if (new File(data.getDataFile()).renameTo(bad))
                    System.out.println("It was kept as " + bad.getName() + " so nothing is lost.");
            }
        } else {
            System.out.println("No saved data yet, let's create your profile.");
        }
        createProfile();
    }

    private static void createProfile() {
        while (true) {
            String name = readText("Name: ", false);
            int age = readInt("Age: ", 1, 120);
            Gender gender = readInt("Gender (1 = male, 2 = female): ", 1, 2) == 1 ? Gender.MALE : Gender.FEMALE;
            boolean metric = readInt("Units (1 = kg/cm, 2 = lb/in): ", 1, 2) == 1;
            double weight = readDouble("Weight (" + (metric ? "kg" : "lb") + "): ", 1, 1000);
            double height = readDouble("Height (" + (metric ? "cm" : "in") + "): ", 1, 300);
            try {
                data.createProfile(new User(name, age, gender,
                        metric ? UnitSystem.METRIC : UnitSystem.POUNDS_INCHES, weight, height));
                System.out.printf("Profile created. Your daily calorie target is %.0f kcal.%n",
                        data.getNutritionLog().getCalorieTarget());
                return;
            } catch (IllegalArgumentException e) {
                System.out.println("Error: " + e.getMessage() + " Please try again.");
            }
        }
    }

    private static void logActivity() {
        System.out.println("1. Running  2. Walking  3. Cycling  4. Swimming  5. Strength training  0. Back");
        int type = readInt("Activity: ", 0, 5);
        if (type == 0) return;
        int minutes = readInt("Duration (minutes): ", 1, 1440);
        LocalDate date = readDate();
        try {
            Activity activity;
            if (type <= 3) {
                double km = readDouble("Distance (km): ", 0.01, 1000);
                if (type == 1) activity = new Running(minutes, km, date);
                else if (type == 2) activity = new Walking(minutes, km, date);
                else activity = new Cycling(minutes, km, date);
            } else {
                ActivityIntensity intensity = readIntensity();
                activity = type == 4 ? new Swimming(minutes, intensity, date)
                                     : new StrengthTraining(minutes, intensity, date);
            }
            data.addActivity(activity);
            System.out.printf("Added: %s (%.0f kcal)%n", activity, activity.calculateCalories(data.getUser()));
        } catch (IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private static void addMeal() {
        MealType[] types = MealType.values();
        for (int i = 0; i < types.length; i++) System.out.print((i + 1) + ". " + types[i].getDisplayName() + "  ");
        System.out.println("0. Back");
        int t = readInt("Meal type: ", 0, types.length);
        if (t == 0) return;

        Meal meal = new Meal(types[t - 1]);
        System.out.println("Enter the foods (leave the name empty to finish).");
        while (true) {
            String name = readText("  Food name: ", true);
            if (name.isEmpty()) break;
            double kcal = readDouble("  Calories: ", 0, 10000);
            double protein = readDouble("  Protein in g (0 if unknown): ", 0, 1000);
            meal.addItem(new FoodItem(name, kcal, protein));
        }
        if (meal.isEmpty()) {
            System.out.println("No food entered, meal not added.");
            return;
        }
        data.addMeal(meal);
        System.out.println("Added: " + meal);
        data.getNutritionLog().getShareWarnings().forEach(w -> System.out.println("! " + w));
    }

    private static void drinkWater() {
        data.addWater(readInt("How many glasses? ", 1, 30));
        System.out.println(data.getWaterIntake().getSummary());
    }

    private static void logSleep() {
        double hours = readDouble("Hours slept: ", 0, 24);
        int quality = readInt("Sleep quality (1-5): ", 1, 5);
        LocalDate date = readDate();
        try {
            SleepRecord record = new SleepRecord(date, hours, quality);
            data.addSleep(record);
            System.out.println("Added: " + record.getSummary());
            System.out.println("Tip: " + record.getTip());
        } catch (InvalidInputException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private static void logMood() {
        for (Mood m : Mood.values()) System.out.print(m.getValue() + ". " + m + "  ");
        System.out.println();
        int value = readInt("Mood (1-5): ", 1, 5);
        String note = readText("Note (optional): ", true);
        try {
            MoodEntry entry = new MoodEntry(value, note);
            data.addMood(entry);
            System.out.println("Added: " + entry.getSummary());
            System.out.println("Tip: " + entry.getMood().getTip());
        } catch (InvalidInputException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private static void showReport(boolean daily) {
        WellnessReport report = new WellnessReport(data);
        String text = daily ? report.dailyReport() : report.weeklyReport();
        System.out.println(text);
        if (readYesNo("Save this report to a file? (y/n): ")) {
            String fileName = report.fileNameFor(daily ? "daily" : "weekly");
            try {
                WellnessReport.saveTo(fileName, text);
                System.out.println("Report saved to " + fileName);
            } catch (IOException e) {
                System.out.println("Could not save the report: " + e.getMessage());
            }
        }
    }

    private static void showGoals() {
        System.out.println("Your goals (least progress first):");
        data.getGoals().forEach(g -> System.out.println("  " + g.getSummary()));
    }

    private static void changeGoal() {
        Goal.Type[] types = Goal.Type.values();
        for (int i = 0; i < types.length; i++) {
            System.out.printf("%d. %s (now %.1f %s)%n", i + 1, types[i].getDisplayName(),
                    data.getGoal(types[i]).getTarget(), types[i].getUnit());
        }
        System.out.printf("%d. Daily calories eaten (now %.0f kcal)%n", types.length + 1,
                data.getNutritionLog().getCalorieTarget());
        System.out.println("0. Back");
        int choice = readInt("Change which goal? ", 0, types.length + 1);
        if (choice == 0) return;
        try {
            if (choice == types.length + 1) {
                data.setDailyCalorieTarget(readDouble("New daily kcal: ", 500, 10000));
            } else {
                Goal.Type type = types[choice - 1];
                data.setGoalTarget(type, readDouble("New target (" + type.getUnit() + "): ", 1, 100000));
            }
            System.out.println("Goal updated.");
        } catch (IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private static void save() {
        try {
            data.save();
            System.out.println("Data saved to " + data.getDataFile() + ".");
        } catch (IOException e) {
            System.out.println("Could not save data: " + e.getMessage());
        }
    }

    private static class InputEnded extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    private static String nextLine() {
        if (!input.hasNextLine()) throw new InputEnded();
        return input.nextLine().trim();
    }

    private static int readInt(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            try {
                int value = Integer.parseInt(nextLine());
                if (value >= min && value <= max) return value;
                System.out.println("Please enter a number from " + min + " to " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("That is not a whole number, try again.");
            }
        }
    }

    private static double readDouble(String prompt, double min, double max) {
        while (true) {
            System.out.print(prompt);
            try {
                double value = Double.parseDouble(nextLine());
                if (value >= min && value <= max) return value;
                System.out.println("Please enter a value from " + min + " to " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("That is not a number, try again.");
            }
        }
    }

    private static String readText(String prompt, boolean allowEmpty) {
        while (true) {
            System.out.print(prompt);
            String text = nextLine();
            if (allowEmpty || !text.isEmpty()) return text;
            System.out.println("This cannot be empty.");
        }
    }

    private static boolean readYesNo(String prompt) {
        while (true) {
            String answer = readText(prompt, false).toLowerCase();
            if (answer.startsWith("y")) return true;
            if (answer.startsWith("n")) return false;
            System.out.println("Please answer y or n.");
        }
    }

    private static LocalDate readDate() {
        while (true) {
            String text = readText("Date (yyyy-mm-dd, empty = today): ", true);
            if (text.isEmpty()) return LocalDate.now();
            try {
                LocalDate date = LocalDate.parse(text);
                if (!date.isAfter(LocalDate.now())) return date;
                System.out.println("The date cannot be in the future.");
            } catch (DateTimeParseException e) {
                System.out.println("Use the format yyyy-mm-dd, e.g. " + LocalDate.now());
            }
        }
    }

    private static ActivityIntensity readIntensity() {
        ActivityIntensity[] levels = ActivityIntensity.values();
        for (int i = 0; i < levels.length; i++) System.out.print((i + 1) + ". " + levels[i] + "  ");
        System.out.println();
        return levels[readInt("Intensity: ", 1, levels.length) - 1];
    }
}
