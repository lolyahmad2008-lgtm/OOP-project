package app;

import activities.Activity;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalDouble;
import model.Trackable;
import model.User;
import nutrition.Meal;
import nutrition.MealType;
import nutrition.NutritionLog;
import wellbeing.MoodEntry;
import wellbeing.SleepRecord;

public class WellnessReport {
    private static final String LINE = "=".repeat(58);
    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("EEE dd MMM");

    private final DataManager data;

    public WellnessReport(DataManager data) {
        if (data == null)
            throw new IllegalArgumentException("Data manager is required");
        this.data = data;
    }

    public WellnessReport() {
        this(DataManager.getInstance());
    }

    public String dailyReport() {
        LocalDate today = LocalDate.now();
        User user = data.getUser();
        StringBuilder sb = new StringBuilder();
        header(sb, "DAILY REPORT for " + user.getName() + " - " + today);

        sb.append("\n-- Activity today --\n");
        List<Activity> todays = data.getActivityTracker().getActivitiesOn(today);
        if (todays.isEmpty()) sb.append("  No activities logged.\n");
        todays.forEach(a -> sb.append(String.format("  %s -> %.0f kcal%n", a, a.calculateCalories(user))));
        sb.append(String.format("  Total: %d min, %.0f kcal burned%n",
                data.getMinutesOn(today), data.getCaloriesBurnedOn(today)));

        sb.append("\n-- Sleep and mood --\n");
        List<SleepRecord> sleep = data.getSleepOn(today);
        List<MoodEntry> moods = data.getMoodsOn(today);
        if (sleep.isEmpty()) sb.append("  No sleep logged for today.\n");
        if (moods.isEmpty()) sb.append("  No mood logged for today.\n");
        sleep.forEach(s -> sb.append("  ").append(s.getSummary()).append('\n'));
        moods.forEach(m -> sb.append("  ").append(m.getSummary()).append('\n'));

        NutritionLog log = data.getNutritionLog();
        sb.append("\n-- Food and water --\n");
        boolean noMeals = true;
        for (MealType type : MealType.values()) {
            for (Meal meal : log.getMealsByType(type)) {
                sb.append("  ").append(meal).append('\n');
                noMeals = false;
            }
        }
        if (noMeals) sb.append("  No meals logged.\n");
        sb.append("  ").append(log.getSummary()).append('\n');
        log.getShareWarnings().forEach(w -> sb.append("  ! ").append(w).append('\n'));
        sb.append("  ").append(data.getWaterIntake().getSummary()).append('\n');

        sb.append("\n-- Today's wellness score --\n");
        scoreBreakdown(sb, data.getDailyTrackables());
        double score = data.getDailyScore();
        sb.append(String.format("  DAILY SCORE: %.1f / 100 (%s)%n", score, rating(score)));

        sb.append("\n-- Tips --\n");
        List<String> tips = data.getReminderMessages();
        if (tips.isEmpty()) sb.append("  Nothing to fix today - keep it up!\n");
        tips.forEach(t -> sb.append("  * ").append(t).append('\n'));
        sb.append(LINE).append('\n');
        return sb.toString();
    }

    public String weeklyReport() {
        LocalDate today = LocalDate.now();
        LocalDate start = DataManager.weekStart();
        StringBuilder sb = new StringBuilder();
        header(sb, "WEEKLY REPORT for " + data.getUser().getName() + " - " + start + " to " + today);

        sb.append(String.format("%n  %-11s %7s %10s %7s %6s%n", "Day", "Active", "Burned", "Sleep", "Mood"));
        int totalMinutes = 0;
        LocalDate bestDay = null;
        int bestMinutes = 0;
        for (LocalDate day = start; !day.isAfter(today); day = day.plusDays(1)) {
            int minutes = data.getMinutesOn(day);
            double sleepHours = data.getSleepOn(day).stream().mapToDouble(SleepRecord::getHours).sum();
            OptionalDouble avgMood = data.getMoodsOn(day).stream().mapToInt(m -> m.getMood().getValue()).average();
            String mood = avgMood.isPresent() ? String.format("%.0f/5", avgMood.getAsDouble()) : "-";
            sb.append(String.format("  %-11s %5d m %5.0f kcal %7s %6s%n", day.format(DAY_FORMAT), minutes,
                    data.getCaloriesBurnedOn(day), sleepHours > 0 ? String.format("%.1f h", sleepHours) : "-", mood));
            totalMinutes += minutes;
            if (minutes > bestMinutes) {
                bestMinutes = minutes;
                bestDay = day;
            }
        }

        sb.append("\n-- Week totals --\n");
        sb.append(String.format("  Active: %d min, %.0f kcal burned%n", totalMinutes, data.getCaloriesBurnedThisWeek()));
        if (bestDay != null)
            sb.append(String.format("  Most active day: %s (%d min)%n", bestDay.format(DAY_FORMAT), bestMinutes));
        sb.append(String.format("  Average sleep: %.1f h over %d night(s)%n",
                data.getAverageSleepThisWeek(), data.getSleepThisWeek().size()));
        List<MoodEntry> moods = data.getMoodsThisWeek();
        if (!moods.isEmpty()) {
            double avgMood = moods.stream().mapToInt(m -> m.getMood().getValue()).average().orElse(0);
            MoodEntry best = moods.stream()
                    .max(Comparator.comparingInt((MoodEntry m) -> m.getMood().getValue())).get();
            sb.append(String.format("  Average mood: %.1f / 5 (best: %s on %s)%n",
                    avgMood, best.getMood(), best.getDate().format(DAY_FORMAT)));
        }

        sb.append("\n-- Goals (least progress first) --\n");
        List<Goal> goals = data.getGoals();
        goals.forEach(g -> sb.append("  ").append(g.getSummary()).append('\n'));
        long achieved = goals.stream().filter(Goal::isAchieved).count();
        sb.append(String.format("  %d of %d goals achieved%n", achieved, goals.size()));

        double score = data.getWeeklyScore();
        sb.append(String.format("%n  WEEKLY SCORE: %.1f / 100 (%s)%n", score, rating(score)));
        sb.append(LINE).append('\n');
        return sb.toString();
    }

    private static void header(StringBuilder sb, String title) {
        sb.append(LINE).append('\n').append("  ").append(title).append('\n').append(LINE).append('\n');
    }

    private static void scoreBreakdown(StringBuilder sb, List<Trackable> items) {
        for (Trackable t : items) {
            sb.append(String.format("  [%5.1f] %s%n", t.getScore(), t.getSummary()));
        }
    }

    public static String rating(double score) {
        if (score >= 85) return "excellent";
        if (score >= 70) return "good";
        if (score >= 50) return "fair";
        return "needs attention";
    }

    public static void saveTo(String fileName, String reportText) throws IOException {
        try (FileWriter writer = new FileWriter(fileName)) {
            writer.write(reportText);
        }
    }

    public String fileNameFor(String kind) {
        return kind + "_report_" + data.getUser().getName().replaceAll("[^A-Za-z0-9]", "_")
                + "_" + LocalDate.now() + ".txt";
    }
}
