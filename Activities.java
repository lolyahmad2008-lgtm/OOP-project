package activities;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import model.Model.Gender;
import model.Model.UnitSystem;
import model.Model.User;

public final class Activities {
    private Activities() {
    }

    public static void main(String[] args) {
        ActivityDemo.main(args);
    }

    public enum ActivityIntensity {
        LIGHT, MODERATE, VIGOROUS
    }

    public abstract static class Activity {
        private static int idCounter = 1;   // static activity-ID counter

        private final int activityId;
        private String name;
        private int durationMinutes;
        private LocalDate date;

        public Activity(String name, int durationMinutes, LocalDate date) {
            setName(name);
            setDurationMinutes(durationMinutes);
            setDate(date);
            this.activityId = idCounter++;
        }

        // overloaded constructor: defaults to today
        public Activity(String name, int durationMinutes) {
            this(name, durationMinutes, LocalDate.now());
        }

        public int getActivityId() { return activityId; }

        public String getName() { return name; }
        public void setName(String name) {
            if (name == null || name.trim().isEmpty()) {
                throw new IllegalArgumentException("Activity name can't be empty.");
            }
            this.name = name.trim();
        }

        public int getDurationMinutes() { return durationMinutes; }
        public void setDurationMinutes(int durationMinutes) {
            if (durationMinutes <= 0) {
                throw new IllegalArgumentException("Duration must be positive.");
            }
            this.durationMinutes = durationMinutes;
        }

        public LocalDate getDate() { return date; }
        public void setDate(LocalDate date) {
            if (date == null) {
                throw new IllegalArgumentException("Date can't be null.");
            }
            if (date.isAfter(LocalDate.now())) {
                throw new IllegalArgumentException("Date can't be in the future.");
            }
            this.date = date;
        }

        /** MET value (metabolic equivalent) for this activity. Each subclass defines its own. */
        public abstract double getMET();

        /** Calories burned = MET x weight(kg) x hours. Handles the user's unit system. */
        public double calculateCalories(User user) {
            if (user == null) {
                throw new IllegalArgumentException("User can't be null.");
            }
            double weightKg = (user.getUnits() == UnitSystem.POUNDS_INCHES)
                    ? user.getWeight() / 2.20462
                    : user.getWeight();
            return getMET() * weightKg * (durationMinutes / 60.0);
        }

        @Override
        public String toString() {
            return "Activity #" + activityId + " | " + name + " on " + date
                    + ", Duration: " + durationMinutes + " min";
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (obj == null || getClass() != obj.getClass()) {
                return false;
            }
            Activity other = (Activity) obj;
            return name.equalsIgnoreCase(other.name)
                    && durationMinutes == other.durationMinutes
                    && date.equals(other.date);
        }
    }

    /** Base class for activities measured by distance (running, walking, cycling). */
    public abstract static class DistanceActivity extends Activity {
        private double distanceKm;

        public DistanceActivity(String name, int durationMinutes, double distanceKm, LocalDate date) {
            super(name, durationMinutes, date);
            setDistanceKm(distanceKm);
        }

        public DistanceActivity(String name, int durationMinutes, double distanceKm) {
            this(name, durationMinutes, distanceKm, LocalDate.now());
        }

        public double getDistanceKm() { return distanceKm; }
        public void setDistanceKm(double distanceKm) {
            if (distanceKm <= 0) {
                throw new IllegalArgumentException("Distance must be positive.");
            }
            this.distanceKm = distanceKm;
        }

        public double getAverageSpeedKmh() {
            return distanceKm / (getDurationMinutes() / 60.0);
        }

        @Override
        public String toString() {
            return super.toString() + String.format(", Distance: %.2f km, Speed: %.1f km/h",
                    distanceKm, getAverageSpeedKmh());
        }

        @Override
        public boolean equals(Object obj) {
            if (!super.equals(obj)) {
                return false;
            }
            DistanceActivity other = (DistanceActivity) obj;
            return Double.compare(distanceKm, other.distanceKm) == 0;
        }
    }

    public static class Running extends DistanceActivity {
        public Running(int durationMinutes, double distanceKm, LocalDate date) {
            super("Running", durationMinutes, distanceKm, date);
        }

        public Running(int durationMinutes, double distanceKm) {
            super("Running", durationMinutes, distanceKm);
        }

        @Override
        public double getMET() {
            double speed = getAverageSpeedKmh();
            if (speed < 8) {
                return 8.3;
            } else if (speed < 10) {
                return 9.8;
            } else if (speed < 12) {
                return 11.0;
            } else {
                return 11.8;
            }
        }
    }

    public static class Walking extends DistanceActivity {
        public Walking(int durationMinutes, double distanceKm, LocalDate date) {
            super("Walking", durationMinutes, distanceKm, date);
        }

        public Walking(int durationMinutes, double distanceKm) {
            super("Walking", durationMinutes, distanceKm);
        }

        @Override
        public double getMET() {
            double speed = getAverageSpeedKmh();
            if (speed < 4) {
                return 2.8;
            } else if (speed < 5.5) {
                return 3.5;
            } else {
                return 4.3;
            }
        }
    }

    public static class Cycling extends DistanceActivity {
        public Cycling(int durationMinutes, double distanceKm, LocalDate date) {
            super("Cycling", durationMinutes, distanceKm, date);
        }

        public Cycling(int durationMinutes, double distanceKm) {
            super("Cycling", durationMinutes, distanceKm);
        }

        @Override
        public double getMET() {
            double speed = getAverageSpeedKmh();
            if (speed < 16) {
                return 4.0;
            } else if (speed < 19) {
                return 6.8;
            } else if (speed < 22) {
                return 8.0;
            } else {
                return 10.0;
            }
        }
    }

    public static class Swimming extends Activity {
        private ActivityIntensity intensity;

        public Swimming(int durationMinutes, ActivityIntensity intensity, LocalDate date) {
            super("Swimming", durationMinutes, date);
            setIntensity(intensity);
        }

        public Swimming(int durationMinutes, ActivityIntensity intensity) {
            this(durationMinutes, intensity, LocalDate.now());
        }

        public ActivityIntensity getIntensity() { return intensity; }
        public void setIntensity(ActivityIntensity intensity) {
            if (intensity == null) {
                throw new IllegalArgumentException("Intensity can't be null.");
            }
            this.intensity = intensity;
        }

        @Override
        public double getMET() {
            switch (intensity) {
                case LIGHT:    return 6.0;
                case MODERATE: return 8.0;
                default:       return 10.0;
            }
        }

        @Override
        public String toString() {
            return super.toString() + ", Intensity: " + intensity;
        }

        @Override
        public boolean equals(Object obj) {
            if (!super.equals(obj)) {
                return false;
            }
            return intensity == ((Swimming) obj).intensity;
        }
    }

    public static class StrengthTraining extends Activity {
        private ActivityIntensity intensity;

        public StrengthTraining(int durationMinutes, ActivityIntensity intensity, LocalDate date) {
            super("Strength Training", durationMinutes, date);
            setIntensity(intensity);
        }

        public StrengthTraining(int durationMinutes, ActivityIntensity intensity) {
            this(durationMinutes, intensity, LocalDate.now());
        }

        public ActivityIntensity getIntensity() { return intensity; }
        public void setIntensity(ActivityIntensity intensity) {
            if (intensity == null) {
                throw new IllegalArgumentException("Intensity can't be null.");
            }
            this.intensity = intensity;
        }

        @Override
        public double getMET() {
            switch (intensity) {
                case LIGHT:    return 3.5;
                case MODERATE: return 5.0;
                default:       return 6.0;
            }
        }

        @Override
        public String toString() {
            return super.toString() + ", Intensity: " + intensity;
        }

        @Override
        public boolean equals(Object obj) {
            if (!super.equals(obj)) {
                return false;
            }
            return intensity == ((StrengthTraining) obj).intensity;
        }
    }

    /** Keeps the activity log for one user and computes totals. */
    public static class ActivityTracker {
        private final User user;
        private final List<Activity> activities = new ArrayList<>();
        private int weeklyGoalMinutes;

        public ActivityTracker(User user, int weeklyGoalMinutes) {
            if (user == null) {
                throw new IllegalArgumentException("User can't be null.");
            }
            this.user = user;
            setWeeklyGoalMinutes(weeklyGoalMinutes);
        }

        // overloaded constructor: WHO recommends 150 min of moderate activity per week
        public ActivityTracker(User user) {
            this(user, 150);
        }

        public User getUser() { return user; }

        public int getWeeklyGoalMinutes() { return weeklyGoalMinutes; }
        public void setWeeklyGoalMinutes(int weeklyGoalMinutes) {
            if (weeklyGoalMinutes <= 0) {
                throw new IllegalArgumentException("Weekly goal must be positive.");
            }
            this.weeklyGoalMinutes = weeklyGoalMinutes;
        }

        public void addActivity(Activity activity) {
            if (activity == null) {
                throw new IllegalArgumentException("Activity can't be null.");
            }
            activities.add(activity);
        }

        public boolean removeActivity(int activityId) {
            return activities.removeIf(a -> a.getActivityId() == activityId);
        }

        /** Returns a copy so callers can't modify the log directly. */
        public List<Activity> getAllActivities() {
            return new ArrayList<>(activities);
        }

        public List<Activity> getActivitiesOn(LocalDate date) {
            List<Activity> result = new ArrayList<>();
            for (Activity a : activities) {
                if (a.getDate().equals(date)) {
                    result.add(a);
                }
            }
            return result;
        }

        public List<Activity> getActivitiesBetween(LocalDate from, LocalDate to) {
            List<Activity> result = new ArrayList<>();
            for (Activity a : activities) {
                if (!a.getDate().isBefore(from) && !a.getDate().isAfter(to)) {
                    result.add(a);
                }
            }
            return result;
        }

        public double getTotalCalories() {
            double total = 0;
            for (Activity a : activities) {
                total += a.calculateCalories(user);
            }
            return total;
        }

        public double getCaloriesOn(LocalDate date) {
            double total = 0;
            for (Activity a : getActivitiesOn(date)) {
                total += a.calculateCalories(user);
            }
            return total;
        }

        public int getTotalMinutes() {
            int total = 0;
            for (Activity a : activities) {
                total += a.getDurationMinutes();
            }
            return total;
        }

        /** Minutes logged in the last 7 days (today included). */
        public int getMinutesThisWeek() {
            LocalDate today = LocalDate.now();
            int total = 0;
            for (Activity a : getActivitiesBetween(today.minusDays(6), today)) {
                total += a.getDurationMinutes();
            }
            return total;
        }

        public boolean isWeeklyGoalReached() {
            return getMinutesThisWeek() >= weeklyGoalMinutes;
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append("Activity log for ").append(user.getName()).append("\n");
            for (Activity a : activities) {
                sb.append("  ").append(a)
                  .append(String.format(" -> %.0f kcal%n", a.calculateCalories(user)));
            }
            sb.append(String.format("Total: %d min, %.0f kcal | Weekly goal: %d/%d min",
                    getTotalMinutes(), getTotalCalories(), getMinutesThisWeek(), weeklyGoalMinutes));
            return sb.toString();
        }
    }

    public static class ActivityDemo {
        public static void main(String[] args) {
            User user = new User("Sara", 25, Gender.FEMALE, UnitSystem.METRIC, 60, 165);
            ActivityTracker tracker = new ActivityTracker(user);

            tracker.addActivity(new Running(30, 5.0));
            tracker.addActivity(new Walking(45, 4.0, LocalDate.now().minusDays(1)));
            tracker.addActivity(new Cycling(60, 20.0, LocalDate.now().minusDays(2)));
            tracker.addActivity(new Swimming(40, ActivityIntensity.MODERATE));
            tracker.addActivity(new StrengthTraining(30, ActivityIntensity.LIGHT));

            System.out.println(tracker);
            System.out.println("Goal reached? " + tracker.isWeeklyGoalReached());
        }
    }
}
