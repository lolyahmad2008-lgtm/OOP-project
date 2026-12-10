package app;

import activities.Activity;
import activities.ActivityIntensity;
import activities.ActivityTracker;
import activities.Cycling;
import activities.DistanceActivity;
import activities.Running;
import activities.StrengthTraining;
import activities.Swimming;
import activities.Walking;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.stream.Collectors;
import model.Gender;
import model.Trackable;
import model.UnitSystem;
import model.User;
import nutrition.FoodItem;
import nutrition.Meal;
import nutrition.MealType;
import nutrition.NutritionLog;
import nutrition.WaterIntake;
import wellbeing.InvalidInputException;
import wellbeing.Mood;
import wellbeing.MoodEntry;
import wellbeing.Reminder;
import wellbeing.SleepRecord;

public final class DataManager {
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
