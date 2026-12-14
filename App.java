package app;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Scanner;
import java.util.function.DoubleSupplier;
import java.util.stream.Collectors;
import activities.Activities.Activity;
import activities.Activities.ActivityIntensity;
import activities.Activities.ActivityTracker;
import activities.Activities.Cycling;
import activities.Activities.DistanceActivity;
import activities.Activities.Running;
import activities.Activities.StrengthTraining;
import activities.Activities.Swimming;
import activities.Activities.Walking;
import model.Model.Gender;
import model.Model.Trackable;
import model.Model.UnitSystem;
import model.Model.User;
import nutrition.Nutrition.FoodItem;
import nutrition.Nutrition.Meal;
import nutrition.Nutrition.MealType;
import nutrition.Nutrition.NutritionLog;
import nutrition.Nutrition.WaterIntake;
import wellbeing.Wellbeing.InvalidInputException;
import wellbeing.Wellbeing.Mood;
import wellbeing.Wellbeing.MoodEntry;
import wellbeing.Wellbeing.Reminder;
import wellbeing.Wellbeing.SleepRecord;

public final class App {
    private App() {
    }

    public static void main(String[] args) {
        Main.main(args);
    }

    public static class Goal implements Trackable, Comparable<Goal> {
        public enum Type {
            ACTIVE_MINUTES("Weekly active minutes", "min"),
            CALORIES_BURNED("Weekly calories burned", "kcal"),
            SLEEP_HOURS("Average sleep (7 days)", "h"),
            WATER_GLASSES("Water today", "glasses");

            private final String displayName;
            private final String unit;

            Type(String displayName, String unit) {
                this.displayName = displayName;
                this.unit = unit;
            }

            public String getDisplayName() { return displayName; }
            public String getUnit() { return unit; }
        }

        private static final int BAR_LENGTH = 10;

        private final Type type;
        private final DoubleSupplier progress;
        private double target;

        public Goal(Type type, double target, DoubleSupplier progress) {
            if (type == null) {
                throw new IllegalArgumentException("Goal type is required");
            }
            if (progress == null) {
                throw new IllegalArgumentException("Progress source is required");
            }
            this.type = type;
            this.progress = progress;
            setTarget(target);
        }

        public Type getType() { return type; }
        public double getTarget() { return target; }

        public void setTarget(double target) {
            if (target <= 0) {
                throw new IllegalArgumentException("Goal target must be positive");
            }
            this.target = target;
        }

        public double getCurrent() {
            return progress.getAsDouble();
        }

        public double getProgressPercent() {
            return Math.min(100.0, 100.0 * getCurrent() / target);
        }

        public boolean isAchieved() {
            return getCurrent() >= target;
        }

        public double getRemaining() {
            return Math.max(0, target - getCurrent());
        }

        public String getProgressBar() {
            int filled = (int) Math.round(getProgressPercent() / 100 * BAR_LENGTH);
            return "[" + "#".repeat(filled) + "-".repeat(BAR_LENGTH - filled) + "]";
        }

        @Override
        public double getScore() {
            return getProgressPercent();
        }

        @Override
        public String getSummary() {
            return String.format("%-23s %s %7.1f / %.1f %s (%.0f%%)%s",
                    type.getDisplayName(), getProgressBar(), getCurrent(), target, type.getUnit(),
                    getProgressPercent(), isAchieved() ? "  achieved!" : "");
        }

        @Override
        public int compareTo(Goal other) {
            return Double.compare(getProgressPercent(), other.getProgressPercent());
        }

        @Override
        public String toString() {
            return getSummary();
        }
    }

    public static final class DataManager {
        public static final String DEFAULT_FILE = "wellness_data.txt";
        private static final String SEP = "|";

        private static DataManager instance;

        private String dataFile = DEFAULT_FILE;
        private User user;
        private ActivityTracker activities;
        private NutritionLog nutrition;
        private WaterIntake water;
        private final List<SleepRecord> sleepRecords = new ArrayList<>();
        private final List<MoodEntry> moodEntries = new ArrayList<>();
        private final Map<Goal.Type, Goal> goals = new EnumMap<>(Goal.Type.class);

        private DataManager() {
        }

        public static DataManager getInstance() {
            if (instance == null) {
                instance = new DataManager();
            }
            return instance;
        }

        public void reset() {
            user = null;
            activities = null;
            nutrition = null;
            water = null;
            sleepRecords.clear();
            moodEntries.clear();
            goals.clear();
        }

        public String getDataFile() { return dataFile; }

        public void setDataFile(String dataFile) {
            if (dataFile == null || dataFile.isBlank()) {
                throw new IllegalArgumentException("File name is required");
            }
            this.dataFile = dataFile;
        }

        public boolean dataFileExists() {
            return new File(dataFile).isFile();
        }

        public boolean hasProfile() { return user != null; }

        public void createProfile(User user) {
            if (user == null) {
                throw new IllegalArgumentException("User cannot be null");
            }
            createProfile(user, 150, NutritionLog.estimateDailyCalories(user), 8);
        }

        public void createProfile(User user, int weeklyMinutes, double dailyCalories, int waterGlasses) {
            if (user == null) {
                throw new IllegalArgumentException("User cannot be null");
            }
            reset();
            this.user = user;
            activities = new ActivityTracker(user, weeklyMinutes);
            nutrition = new NutritionLog(user, dailyCalories);
            water = new WaterIntake(waterGlasses);

            goals.put(Goal.Type.ACTIVE_MINUTES,
                    new Goal(Goal.Type.ACTIVE_MINUTES, weeklyMinutes, () -> activities.getMinutesThisWeek()));
            goals.put(Goal.Type.CALORIES_BURNED,
                    new Goal(Goal.Type.CALORIES_BURNED, 1500, this::getCaloriesBurnedThisWeek));
            goals.put(Goal.Type.SLEEP_HOURS,
                    new Goal(Goal.Type.SLEEP_HOURS, SleepRecord.RECOMMENDED_HOURS, this::getAverageSleepThisWeek));
            goals.put(Goal.Type.WATER_GLASSES,
                    new Goal(Goal.Type.WATER_GLASSES, waterGlasses, () -> water.getGlasses()));
        }

        public void updateProfile(User newUser) {
            requireProfile();
            if (newUser == null) {
                throw new IllegalArgumentException("User cannot be null");
            }
            List<Activity> oldActivities = activities.getAllActivities();
            List<Meal> oldMeals = new ArrayList<>();
            for (MealType type : MealType.values()) {
                oldMeals.addAll(nutrition.getMealsByType(type));
            }
            List<SleepRecord> oldSleep = new ArrayList<>(sleepRecords);
            List<MoodEntry> oldMoods = new ArrayList<>(moodEntries);
            int weeklyMinutes = activities.getWeeklyGoalMinutes();
            int waterTarget = water.getTargetGlasses();
            int glasses = water.getGlasses();
            double burnTarget = goals.get(Goal.Type.CALORIES_BURNED).getTarget();
            double sleepTarget = goals.get(Goal.Type.SLEEP_HOURS).getTarget();

            createProfile(newUser, weeklyMinutes, NutritionLog.estimateDailyCalories(newUser), waterTarget);
            oldActivities.forEach(activities::addActivity);
            oldMeals.forEach(nutrition::addMeal);
            if (glasses > 0) {
                water.addGlass(glasses);
            }
            sleepRecords.addAll(oldSleep);
            moodEntries.addAll(oldMoods);
            goals.get(Goal.Type.CALORIES_BURNED).setTarget(burnTarget);
            goals.get(Goal.Type.SLEEP_HOURS).setTarget(sleepTarget);
        }

        public static String dataFileFor(String name) {
            String clean = name == null ? "" : name.trim().toLowerCase().replaceAll("[^a-z0-9]+", "_")
                    .replaceAll("^_+|_+$", "");
            return "wellness_" + (clean.isEmpty() ? "user" : clean) + ".txt";
        }

        private void requireProfile() {
            if (user == null) {
                throw new IllegalStateException("Create or load a profile first");
            }
        }

        public User getUser() { requireProfile(); return user; }
        public ActivityTracker getActivityTracker() { requireProfile(); return activities; }
        public NutritionLog getNutritionLog() { requireProfile(); return nutrition; }
        public WaterIntake getWaterIntake() { requireProfile(); return water; }
        public List<SleepRecord> getSleepRecords() { return List.copyOf(sleepRecords); }
        public List<MoodEntry> getMoodEntries() { return List.copyOf(moodEntries); }

        public void addActivity(Activity activity) {
            requireProfile();
            activities.addActivity(activity);
        }

        public void addMeal(Meal meal) {
            requireProfile();
            nutrition.addMeal(meal);
        }

        public void addWater(int glasses) {
            requireProfile();
            water.addGlass(glasses);
        }

        public void addSleep(SleepRecord record) {
            requireProfile();
            if (record == null) {
                throw new IllegalArgumentException("Sleep record cannot be null");
            }
            sleepRecords.add(record);
        }

        public void addMood(MoodEntry entry) {
            requireProfile();
            if (entry == null) {
                throw new IllegalArgumentException("Mood entry cannot be null");
            }
            moodEntries.add(entry);
        }

        public Goal getGoal(Goal.Type type) {
            requireProfile();
            return goals.get(type);
        }

        public List<Goal> getGoals() {
            return goals.values().stream().sorted().collect(Collectors.toList());
        }

        public void setGoalTarget(Goal.Type type, double target) {
            requireProfile();
            double max = maxTarget(type);
            if (target <= 0 || target > max) {
                throw new IllegalArgumentException(type.getDisplayName() + " target must be between 1 and "
                        + (long) max + " " + type.getUnit() + ".");
            }
            switch (type) {
                case ACTIVE_MINUTES:
                    activities.setWeeklyGoalMinutes((int) Math.round(target));
                    break;
                case WATER_GLASSES:
                    WaterIntake newWater = new WaterIntake((int) Math.round(target));
                    if (water.getGlasses() > 0) {
                        newWater.addGlass(water.getGlasses());
                    }
                    water = newWater;
                    break;
                default:
                    break;
            }
            goals.get(type).setTarget(target);
        }

        public static double maxTarget(Goal.Type type) {
            switch (type) {
                case ACTIVE_MINUTES:
                    return 7 * 24 * 60;
                case CALORIES_BURNED:
                    return 50000;
                case SLEEP_HOURS:
                    return SleepRecord.MAX_HOURS;
                default:
                    return 40;
            }
        }

        public void setDailyCalorieTarget(double calories) {
            requireProfile();
            NutritionLog newLog = new NutritionLog(user, calories);
            for (MealType type : MealType.values()) {
                nutrition.getMealsByType(type).forEach(newLog::addMeal);
            }
            nutrition = newLog;
        }

        public static LocalDate weekStart() {
            return LocalDate.now().minusDays(6);
        }

        private static boolean inLastWeek(LocalDate date) {
            return !date.isBefore(weekStart()) && !date.isAfter(LocalDate.now());
        }

        public double getCaloriesBurnedOn(LocalDate date) {
            requireProfile();
            return activities.getCaloriesOn(date);
        }

        public int getMinutesOn(LocalDate date) {
            requireProfile();
            return activities.getActivitiesOn(date).stream().mapToInt(Activity::getDurationMinutes).sum();
        }

        public double getCaloriesBurnedThisWeek() {
            requireProfile();
            return activities.getActivitiesBetween(weekStart(), LocalDate.now()).stream()
                    .mapToDouble(a -> a.calculateCalories(user))
                    .sum();
        }

        public List<SleepRecord> getSleepOn(LocalDate date) {
            return sleepRecords.stream().filter(r -> r.getDate().equals(date)).collect(Collectors.toList());
        }

        public List<MoodEntry> getMoodsOn(LocalDate date) {
            return moodEntries.stream().filter(m -> m.getDate().equals(date)).collect(Collectors.toList());
        }

        public List<SleepRecord> getSleepThisWeek() {
            return sleepRecords.stream().filter(r -> inLastWeek(r.getDate())).collect(Collectors.toList());
        }

        public List<MoodEntry> getMoodsThisWeek() {
            return moodEntries.stream().filter(m -> inLastWeek(m.getDate())).collect(Collectors.toList());
        }

        public double getAverageSleepThisWeek() {
            return getSleepThisWeek().stream().mapToDouble(SleepRecord::getHours).average().orElse(0);
        }

        public List<Trackable> getDailyTrackables() {
            requireProfile();
            List<Trackable> list = new ArrayList<>();
            list.addAll(getSleepOn(LocalDate.now()));
            list.addAll(getMoodsOn(LocalDate.now()));
            list.add(nutrition);
            list.add(water);
            return list;
        }

        public List<Trackable> getWeeklyTrackables() {
            requireProfile();
            List<Trackable> list = new ArrayList<>();
            list.addAll(getSleepThisWeek());
            list.addAll(getMoodsThisWeek());
            list.addAll(goals.values());
            return list;
        }

        public static double averageScore(List<? extends Trackable> items) {
            return items.stream().mapToDouble(Trackable::getScore).average().orElse(0);
        }

        public double getDailyScore() {
            return averageScore(getDailyTrackables());
        }

        public double getWeeklyScore() {
            return averageScore(getWeeklyTrackables());
        }

        public List<String> getReminderMessages() {
            requireProfile();
            List<Reminder> reminders = new ArrayList<>();
            reminders.addAll(getSleepOn(LocalDate.now()));
            reminders.addAll(getMoodsOn(LocalDate.now()));
            reminders.add(nutrition);
            reminders.add(water);

            List<String> messages = reminders.stream()
                    .filter(Reminder::needsReminder)
                    .map(Reminder::getReminderMessage)
                    .collect(Collectors.toList());
            if (!activities.isWeeklyGoalReached()) {
                int left = activities.getWeeklyGoalMinutes() - activities.getMinutesThisWeek();
                messages.add("You need " + left + " more active minutes to reach this week's goal.");
            }
            return messages;
        }

        public void save() throws IOException {
            requireProfile();
            try (PrintWriter out = new PrintWriter(new FileWriter(dataFile))) {
                out.println(join("USER", clean(user.getName()), user.getAge(), user.getGender(),
                        user.getUnits(), user.getWeight(), user.getHeight(), clean(user.getGoal())));
                out.println(join("GOALS", activities.getWeeklyGoalMinutes(), nutrition.getCalorieTarget(),
                        water.getTargetGlasses(), goals.get(Goal.Type.CALORIES_BURNED).getTarget(),
                        goals.get(Goal.Type.SLEEP_HOURS).getTarget()));
                out.println(join("DAY", LocalDate.now()));
                out.println(join("WATER", water.getGlasses()));

                for (Activity a : activities.getAllActivities()) {
                    out.println(activityLine(a));
                }
                for (SleepRecord s : sleepRecords) {
                    out.println(join("SLEEP", s.getDate(), s.getHours(), s.getQuality()));
                }
                for (MoodEntry m : moodEntries) {
                    out.println(join("MOOD", m.getDate(), m.getMood().getValue(), clean(m.getNote())));
                }
                for (MealType type : MealType.values()) {
                    for (Meal meal : nutrition.getMealsByType(type)) {
                        out.println(join("MEAL", type));
                        for (FoodItem f : meal.getItems()) {
                            out.println(join("FOOD", clean(f.getName()), f.getCalories(), f.getProteinGrams()));
                        }
                    }
                }
            }
        }

        private static String activityLine(Activity a) {
            Object extra;
            if (a instanceof DistanceActivity) {
                extra = ((DistanceActivity) a).getDistanceKm();
            } else if (a instanceof Swimming) {
                extra = ((Swimming) a).getIntensity();
            } else if (a instanceof StrengthTraining) {
                extra = ((StrengthTraining) a).getIntensity();
            } else {
                throw new IllegalArgumentException("Unknown activity type: " + a.getName());
            }
            return join("ACTIVITY", a.getName(), a.getDate(), a.getDurationMinutes(), extra);
        }

        private static String join(Object... fields) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < fields.length; i++) {
                if (i > 0) {
                    sb.append(SEP);
                }
                sb.append(fields[i]);
            }
            return sb.toString();
        }

        private static String clean(String text) {
            return text == null ? "" : text.replace(SEP, "/").replace('\n', ' ').replace('\r', ' ');
        }

        public void load() throws IOException {
            reset();
            try (Scanner input = new Scanner(new File(dataFile))) {
                User fileUser = null;
                Meal currentMeal = null;
                boolean sameDay = true;
                int lineNo = 0;

                while (input.hasNextLine()) {
                    String line = input.nextLine().trim();
                    lineNo++;
                    if (line.isEmpty()) {
                        continue;
                    }
                    String[] p = line.split("\\|", -1);

                    try {
                        if (p[0].equals("USER")) {
                            need(p, 7);
                            String goalText = p.length > 7 && !p[7].isBlank() ? p[7] : "Stay healthy";
                            fileUser = new User(p[1], Integer.parseInt(p[2]), Gender.valueOf(p[3]),
                                    UnitSystem.valueOf(p[4]), Double.parseDouble(p[5]), Double.parseDouble(p[6]),
                                    goalText);
                            continue;
                        }
                        if (fileUser == null) {
                            throw new IOException("the file must start with a USER line");
                        }

                        if (p[0].equals("GOALS")) {
                            need(p, 6);
                            createProfile(fileUser, Integer.parseInt(p[1]), Double.parseDouble(p[2]),
                                    Integer.parseInt(p[3]));
                            goals.get(Goal.Type.CALORIES_BURNED).setTarget(Double.parseDouble(p[4]));
                            goals.get(Goal.Type.SLEEP_HOURS).setTarget(Double.parseDouble(p[5]));
                            continue;
                        }
                        if (user == null) {
                            createProfile(fileUser);
                        }

                        switch (p[0]) {
                            case "DAY":
                                need(p, 2);
                                sameDay = LocalDate.parse(p[1]).equals(LocalDate.now());
                                break;
                            case "WATER":
                                need(p, 2);
                                int glasses = Integer.parseInt(p[1]);
                                if (sameDay && glasses > 0) {
                                    water.addGlass(glasses);
                                }
                                break;
                            case "ACTIVITY":
                                need(p, 5);
                                activities.addActivity(parseActivity(p));
                                break;
                            case "SLEEP":
                                need(p, 4);
                                sleepRecords.add(new SleepRecord(LocalDate.parse(p[1]),
                                        Double.parseDouble(p[2]), Integer.parseInt(p[3])));
                                break;
                            case "MOOD":
                                need(p, 4);
                                moodEntries.add(new MoodEntry(LocalDate.parse(p[1]),
                                        Mood.fromValue(Integer.parseInt(p[2])), p[3]));
                                break;
                            case "MEAL":
                                need(p, 2);
                                currentMeal = new Meal(MealType.valueOf(p[1]));
                                if (sameDay) {
                                    nutrition.addMeal(currentMeal);
                                }
                                break;
                            case "FOOD":
                                need(p, 4);
                                if (currentMeal == null) {
                                    throw new IOException("FOOD line with no MEAL before it");
                                }
                                currentMeal.addItem(new FoodItem(p[1], Double.parseDouble(p[2]),
                                        Double.parseDouble(p[3])));
                                break;
                            default:
                                throw new IOException("unknown record type '" + p[0] + "'");
                        }
                    } catch (NumberFormatException e) {
                        throw lineError(lineNo, "a number is not valid (" + e.getMessage() + ")");
                    } catch (DateTimeParseException e) {
                        throw lineError(lineNo, "a date is not valid (" + e.getParsedString() + ")");
                    } catch (InvalidInputException | IllegalArgumentException | IOException e) {
                        throw lineError(lineNo, e.getMessage());
                    }
                }
                if (fileUser == null) {
                    throw new IOException("no user found in " + dataFile);
                }
                if (user == null) {
                    createProfile(fileUser);
                }
            } catch (IOException e) {
                reset();
                throw e;
            }
        }

        private IOException lineError(int lineNo, String message) {
            return new IOException("Line " + lineNo + ": " + message);
        }

        private static Activity parseActivity(String[] p) throws IOException {
            LocalDate date = LocalDate.parse(p[2]);
            int minutes = Integer.parseInt(p[3]);
            switch (p[1]) {
                case "Running":           return new Running(minutes, Double.parseDouble(p[4]), date);
                case "Walking":           return new Walking(minutes, Double.parseDouble(p[4]), date);
                case "Cycling":           return new Cycling(minutes, Double.parseDouble(p[4]), date);
                case "Swimming":          return new Swimming(minutes, ActivityIntensity.valueOf(p[4]), date);
                case "Strength Training": return new StrengthTraining(minutes, ActivityIntensity.valueOf(p[4]), date);
                default: throw new IOException("unknown activity '" + p[1] + "'");
            }
        }

        private static void need(String[] parts, int count) throws IOException {
            if (parts.length < count) {
                throw new IOException(parts[0] + " needs " + count + " fields, found " + parts.length);
            }
        }
    }

    public static class WellnessReport {
        private static final String LINE = "=".repeat(58);
        private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("EEE dd MMM");

        private final DataManager data;

        public WellnessReport(DataManager data) {
            if (data == null) {
                throw new IllegalArgumentException("Data manager is required");
            }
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
            if (todays.isEmpty()) {
                sb.append("  No activities logged.\n");
            }
            todays.forEach(a -> sb.append(String.format("  %s -> %.0f kcal%n", a, a.calculateCalories(user))));
            sb.append(String.format("  Total: %d min, %.0f kcal burned%n",
                    data.getMinutesOn(today), data.getCaloriesBurnedOn(today)));

            sb.append("\n-- Sleep and mood --\n");
            List<SleepRecord> sleep = data.getSleepOn(today);
            List<MoodEntry> moods = data.getMoodsOn(today);
            if (sleep.isEmpty()) {
                sb.append("  No sleep logged for today.\n");
            }
            if (moods.isEmpty()) {
                sb.append("  No mood logged for today.\n");
            }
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
            if (noMeals) {
                sb.append("  No meals logged.\n");
            }
            sb.append("  ").append(log.getSummary()).append('\n');
            log.getShareWarnings().forEach(w -> sb.append("  ! ").append(w).append('\n'));
            sb.append("  ").append(data.getWaterIntake().getSummary()).append('\n');

            sb.append("\n-- Today's wellness score --\n");
            scoreBreakdown(sb, data.getDailyTrackables());
            double score = data.getDailyScore();
            sb.append(String.format("  DAILY SCORE: %.1f / 100 (%s)%n", score, rating(score)));

            sb.append("\n-- Tips --\n");
            List<String> tips = data.getReminderMessages();
            if (tips.isEmpty()) {
                sb.append("  Nothing to fix today - keep it up!\n");
            }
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
            if (bestDay != null) {
                sb.append(String.format("  Most active day: %s (%d min)%n", bestDay.format(DAY_FORMAT), bestMinutes));
            }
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
            if (score >= 85) {
                return "excellent";
            }
            if (score >= 70) {
                return "good";
            }
            if (score >= 50) {
                return "fair";
            }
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

    public static class Main {
        private static final Scanner input = new Scanner(System.in);
        private static final DataManager data = DataManager.getInstance();

        public static void main(String[] args) {
            if (args.length > 0) {
                data.setDataFile(args[0]);
            }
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
                if (data.hasProfile()) {
                    save();
                }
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
                    if (new File(data.getDataFile()).renameTo(bad)) {
                        System.out.println("It was kept as " + bad.getName() + " so nothing is lost.");
                    }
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
            if (type == 0) {
                return;
            }
            int minutes = readInt("Duration (minutes): ", 1, 1440);
            LocalDate date = readDate();
            try {
                Activity activity;
                if (type <= 3) {
                    double km = readDouble("Distance (km): ", 0.01, 1000);
                    if (type == 1) {
                        activity = new Running(minutes, km, date);
                    } else if (type == 2) {
                        activity = new Walking(minutes, km, date);
                    } else {
                        activity = new Cycling(minutes, km, date);
                    }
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
            for (int i = 0; i < types.length; i++) {
                System.out.print((i + 1) + ". " + types[i].getDisplayName() + "  ");
            }
            System.out.println("0. Back");
            int t = readInt("Meal type: ", 0, types.length);
            if (t == 0) {
                return;
            }

            Meal meal = new Meal(types[t - 1]);
            System.out.println("Enter the foods (leave the name empty to finish).");
            while (true) {
                String name = readText("  Food name: ", true);
                if (name.isEmpty()) {
                    break;
                }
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
            for (Mood m : Mood.values()) {
                System.out.print(m.getValue() + ". " + m + "  ");
            }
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
            if (choice == 0) {
                return;
            }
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
            if (!input.hasNextLine()) {
                throw new InputEnded();
            }
            return input.nextLine().trim();
        }

        private static int readInt(String prompt, int min, int max) {
            while (true) {
                System.out.print(prompt);
                try {
                    int value = Integer.parseInt(nextLine());
                    if (value >= min && value <= max) {
                        return value;
                    }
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
                    if (value >= min && value <= max) {
                        return value;
                    }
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
                if (allowEmpty || !text.isEmpty()) {
                    return text;
                }
                System.out.println("This cannot be empty.");
            }
        }

        private static boolean readYesNo(String prompt) {
            while (true) {
                String answer = readText(prompt, false).toLowerCase();
                if (answer.startsWith("y")) {
                    return true;
                }
                if (answer.startsWith("n")) {
                    return false;
                }
                System.out.println("Please answer y or n.");
            }
        }

        private static LocalDate readDate() {
            while (true) {
                String text = readText("Date (yyyy-mm-dd, empty = today): ", true);
                if (text.isEmpty()) {
                    return LocalDate.now();
                }
                try {
                    LocalDate date = LocalDate.parse(text);
                    if (!date.isAfter(LocalDate.now())) {
                        return date;
                    }
                    System.out.println("The date cannot be in the future.");
                } catch (DateTimeParseException e) {
                    System.out.println("Use the format yyyy-mm-dd, e.g. " + LocalDate.now());
                }
            }
        }

        private static ActivityIntensity readIntensity() {
            ActivityIntensity[] levels = ActivityIntensity.values();
            for (int i = 0; i < levels.length; i++) {
                System.out.print((i + 1) + ". " + levels[i] + "  ");
            }
            System.out.println();
            return levels[readInt("Intensity: ", 1, levels.length) - 1];
        }
    }

    public static class AppTest {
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
            check("impossible sleep goal rejected", rejects(() -> dm.setGoalTarget(Goal.Type.SLEEP_HOURS, 200)));
            check("zero goal rejected", rejects(() -> dm.setGoalTarget(Goal.Type.WATER_GLASSES, 0)));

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

            System.out.println("--- Entering personal info again ---");
            dm.setDataFile(DataManager.DEFAULT_FILE);
            dm.createProfile(sara);
            dm.addActivity(new Running(30, 5.0));
            dm.addSleep(new SleepRecord(today, 7, 4));
            dm.addMood(new MoodEntry(Mood.HAPPY));
            dm.addMeal(lunch);
            dm.addWater(3);
            dm.setGoalTarget(Goal.Type.SLEEP_HOURS, 7.5);
            User lighter = new User("Sara", 26, Gender.FEMALE, UnitSystem.METRIC, 58, 165);
            dm.updateProfile(lighter);
            check("new personal info is used", dm.getUser().getWeight() == 58 && dm.getUser().getAge() == 26);
            check("calorie target follows the new info",
                    close(dm.getNutritionLog().getCalorieTarget(), NutritionLog.estimateDailyCalories(lighter)));
            check("history kept after re-entering info", dm.getActivityTracker().getAllActivities().size() == 1
                    && dm.getSleepRecords().size() == 1 && dm.getMoodEntries().size() == 1
                    && dm.getNutritionLog().getTotalCalories() == 700 && dm.getWaterIntake().getGlasses() == 3);
            check("goal targets kept", dm.getGoal(Goal.Type.SLEEP_HOURS).getTarget() == 7.5);
            check("goals still follow the live data", dm.getGoal(Goal.Type.WATER_GLASSES).getCurrent() == 3);
            check("one data file per name", DataManager.dataFileFor(" Sara ").equals("wellness_sara.txt")
                    && DataManager.dataFileFor("Omar Ali").equals("wellness_omar_ali.txt"));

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
}
