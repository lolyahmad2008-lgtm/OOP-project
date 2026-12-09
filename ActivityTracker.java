package activities;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import model.User;

/** Keeps the activity log for one user and computes totals. */
public class ActivityTracker {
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
            if (a.getDate().equals(date)) result.add(a);
        }
        return result;
    }

    public List<Activity> getActivitiesBetween(LocalDate from, LocalDate to) {
        List<Activity> result = new ArrayList<>();
        for (Activity a : activities) {
            if (!a.getDate().isBefore(from) && !a.getDate().isAfter(to)) result.add(a);
        }
        return result;
    }

    public double getTotalCalories() {
        double total = 0;
        for (Activity a : activities) total += a.calculateCalories(user);
        return total;
    }

    public double getCaloriesOn(LocalDate date) {
        double total = 0;
        for (Activity a : getActivitiesOn(date)) total += a.calculateCalories(user);
        return total;
    }

    public int getTotalMinutes() {
        int total = 0;
        for (Activity a : activities) total += a.getDurationMinutes();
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
