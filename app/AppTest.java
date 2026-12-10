package app;

import activities.ActivityIntensity;
import activities.Running;
import activities.Swimming;
import activities.Walking;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDate;
import model.Gender;
import model.UnitSystem;
import model.User;
import nutrition.FoodItem;
import nutrition.Meal;
import nutrition.MealType;
import wellbeing.Mood;
import wellbeing.MoodEntry;
import wellbeing.SleepRecord;

public class AppTest {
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

    private static boolean rejects(Runnable code) {
        try {
            code.run();
            return false;
        } catch (IllegalArgumentException | IllegalStateException e) {
            return true;
        }
    }

    private static boolean close(double a, double b) {
        return Math.abs(a - b) < 0.01;
    }

    public static void main(String[] args) throws Exception {
        LocalDate today = LocalDate.now();
        User sara = new User("Sara", 25, Gender.FEMALE, UnitSystem.METRIC, 60, 165);

        System.out.println("--- Goal ---");
        double[] value = {3};
        Goal g = new Goal(Goal.Type.WATER_GLASSES, 6, () -> value[0]);
        check("progress read through the lambda", close(g.getProgressPercent(), 50));
        check("progress bar half full", g.getProgressBar().equals("[#####-----]"));
        value[0] = 9;
        check("goal follows live data and caps at 100%", g.getProgressPercent() == 100 && g.isAchieved());
        check("remaining never below 0", g.getRemaining() == 0);
        check("score equals progress", g.getScore() == 100);
        check("zero target rejected", rejects(() -> new Goal(Goal.Type.SLEEP_HOURS, 0, () -> 1)));
        check("missing type rejected", rejects(() -> new Goal(null, 5, () -> 1)));
        Goal low = new Goal(Goal.Type.SLEEP_HOURS, 8, () -> 2);
        check("compareTo: less progress comes first", low.compareTo(g) < 0);

        System.out.println("--- DataManager (singleton) ---");
        DataManager dm = DataManager.getInstance();
        check("getInstance always returns the same object", dm == DataManager.getInstance());
        dm.reset();
        check("no profile after reset", !dm.hasProfile());
        check("using data without a profile is refused", rejects(dm::getDailyScore));
        dm.createProfile(sara);
        check("default targets", dm.getActivityTracker().getWeeklyGoalMinutes() == 150
                && dm.getWaterIntake().getTargetGlasses() == 8
                && close(dm.getNutritionLog().getCalorieTarget(), 1883.35));
        check("four goals", dm.getGoals().size() == 4);

        dm.addActivity(new Running(30, 5.0));
        dm.addActivity(new Walking(45, 4.0, today.minusDays(2)));
        dm.addActivity(new Swimming(40, ActivityIntensity.MODERATE, today.minusDays(10)));
        dm.addSleep(new SleepRecord(today, 6, 3));
        dm.addSleep(new SleepRecord(today.minusDays(1), 8, 4));
        dm.addSleep(new SleepRecord(today.minusDays(20), 2, 1));
        dm.addMood(new MoodEntry(Mood.STRESSED));
        dm.addMood(new MoodEntry(today.minusDays(3), Mood.HAPPY, "Good day"));
        Meal lunch = new Meal(MealType.LUNCH);
        lunch.addItem(new FoodItem("Chicken", 700, 50));
        dm.addMeal(lunch);
        dm.addWater(4);

        check("active-minutes goal counts the last 7 days", dm.getGoal(Goal.Type.ACTIVE_MINUTES).getCurrent() == 75);
        check("sleep goal averages the last 7 days", close(dm.getGoal(Goal.Type.SLEEP_HOURS).getCurrent(), 7));
        check("water goal follows the water intake", dm.getGoal(Goal.Type.WATER_GLASSES).getCurrent() == 4);
        double burned = new Running(30, 5.0).calculateCalories(sara) + new Walking(45, 4.0).calculateCalories(sara);
        check("calories burned this week (stream sum)", close(dm.getCaloriesBurnedThisWeek(), burned));
        check("goals sorted least progress first", dm.getGoals().get(0).getProgressPercent()
                <= dm.getGoals().get(3).getProgressPercent());

        check("daily trackables: sleep, mood, nutrition, water", dm.getDailyTrackables().size() == 4);
        check("weekly trackables: 2 sleep, 2 moods, 4 goals", dm.getWeeklyTrackables().size() == 8);
        check("daily score is the average of its trackables",
                close(dm.getDailyScore(), DataManager.averageScore(dm.getDailyTrackables())));
        check("scores within 0-100", dm.getDailyScore() >= 0 && dm.getWeeklyScore() <= 100);
        check("stressed mood gives a reminder", dm.getReminderMessages().contains(Mood.STRESSED.getTip()));
        check("missing active minutes reminded",
                dm.getReminderMessages().stream().anyMatch(m -> m.startsWith("You need 75 more")));

        dm.setGoalTarget(Goal.Type.ACTIVE_MINUTES, 200);
        check("minutes goal also updates the tracker", dm.getActivityTracker().getWeeklyGoalMinutes() == 200);
        dm.setGoalTarget(Goal.Type.WATER_GLASSES, 10);
        check("water goal keeps glasses drunk", dm.getWaterIntake().getGlasses() == 4
                && dm.getWaterIntake().getTargetGlasses() == 10);
        check("water goal reads the new water intake", dm.getGoal(Goal.Type.WATER_GLASSES).getCurrent() == 4);
        dm.setDailyCalorieTarget(2200);
        check("calorie target changed, meals kept", dm.getNutritionLog().getCalorieTarget() == 2200
                && dm.getNutritionLog().getTotalCalories() == 700);
        dm.setGoalTarget(Goal.Type.CALORIES_BURNED, 1800);

        System.out.println("--- WellnessReport ---");
        WellnessReport report = new WellnessReport();
        String daily = report.dailyReport();
        String weekly = report.weeklyReport();
        System.out.println(daily);
        System.out.println(weekly);
        check("daily report sections", daily.contains("-- Activity today") && daily.contains("-- Food and water")
                && daily.contains("DAILY SCORE") && daily.contains("-- Tips"));
        check("daily report has today's run only", daily.contains("Running") && !daily.contains("Walking"));
        check("weekly report has 7 day rows", weekly.lines().filter(l -> l.matches("  \\w{3} \\d\\d .*")).count() == 7);
        check("weekly report leaves out the old swim", !weekly.contains("Swimming"));
        check("weekly report has score and goals", weekly.contains("WEEKLY SCORE") && weekly.contains("goals achieved"));
        check("rating words", WellnessReport.rating(90).equals("excellent")
                && WellnessReport.rating(10).equals("needs attention"));
        File reportFile = File.createTempFile("report", ".txt");
        WellnessReport.saveTo(reportFile.getPath(), daily);
        check("report written with FileWriter", reportFile.length() > 0);
        reportFile.delete();

        System.out.println("--- Save and load ---");
        File file = File.createTempFile("wellness", ".txt");
        dm.setDataFile(file.getPath());
        dm.addMood(new MoodEntry(4, "Done | finally"));
        double dailyBefore = dm.getDailyScore();
        double weeklyBefore = dm.getWeeklyScore();
        dm.save();
        dm.reset();
        dm.load();
        check("user restored", dm.getUser().getName().equals("Sara") && dm.getUser().getAge() == 25);
        check("user's goal text restored", dm.getUser().getGoal().equals("Stay healthy"));
        check("activities restored", dm.getActivityTracker().getAllActivities().size() == 3);
        check("sleep and mood restored", dm.getSleepRecords().size() == 3 && dm.getMoodEntries().size() == 3);
        check("separator in a note made safe", dm.getMoodEntries().get(2).getNote().equals("Done / finally"));
        check("today's meals and water restored", dm.getNutritionLog().getTotalCalories() == 700
                && dm.getWaterIntake().getGlasses() == 4);
        check("goal targets restored", dm.getGoal(Goal.Type.ACTIVE_MINUTES).getTarget() == 200
                && dm.getGoal(Goal.Type.CALORIES_BURNED).getTarget() == 1800
                && dm.getGoal(Goal.Type.WATER_GLASSES).getTarget() == 10
                && dm.getNutritionLog().getCalorieTarget() == 2200);
        check("same scores after reload", close(dm.getDailyScore(), dailyBefore)
                && close(dm.getWeeklyScore(), weeklyBefore));

        writeFile(file, "USER|Ali|30|MALE|METRIC|80|180", "GOALS|150|2500|8|1500|8",
                "DAY|" + today.minusDays(1), "WATER|6", "SLEEP|" + today.minusDays(1) + "|7|4",
                "MEAL|DINNER", "FOOD|Pasta|500|18");
        dm.load();
        check("a new day starts with no meals or water", dm.getNutritionLog().getTotalCalories() == 0
                && dm.getWaterIntake().getGlasses() == 0);
        check("history is kept on a new day", dm.getSleepRecords().size() == 1);

        check("bad number names its line", badFile(dm, file, "Line 2", "USER|Ali|30|MALE|METRIC|80|180", "WATER|lots"));
        check("invalid sleep names its line", badFile(dm, file, "Line 2",
                "USER|Ali|30|MALE|METRIC|80|180", "SLEEP|" + today + "|30|4"));
        check("unknown record names its line", badFile(dm, file, "Line 2", "USER|Ali|30|MALE|METRIC|80|180", "PIZZA|1"));
        check("file must start with USER", badFile(dm, file, "Line 1", "WATER|3"));
        check("nothing kept after a failed load", !dm.hasProfile());
        dm.setDataFile(file.getPath() + ".missing");
        check("missing file gives FileNotFoundException", throwsNotFound(dm));
        file.delete();
        dm.setDataFile(DataManager.DEFAULT_FILE);

        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void writeFile(File file, String... lines) throws IOException {
        try (PrintWriter out = new PrintWriter(file)) {
            for (String line : lines) {
                out.println(line);
            }
        }
    }

    private static boolean badFile(DataManager dm, File file, String expectedStart, String... lines)
            throws IOException {
        writeFile(file, lines);
        try {
            dm.load();
            return false;
        } catch (IOException e) {
            System.out.println("      (" + e.getMessage() + ")");
            return e.getMessage().startsWith(expectedStart);
        }
    }

    private static boolean throwsNotFound(DataManager dm) {
        try {
            dm.load();
            return false;
        } catch (FileNotFoundException e) {
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
