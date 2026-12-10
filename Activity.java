package activities;

import java.time.LocalDate;
import model.UnitSystem;
import model.User;

public abstract class Activity {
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
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        Activity other = (Activity) obj;
        return name.equalsIgnoreCase(other.name)
                && durationMinutes == other.durationMinutes
                && date.equals(other.date);
    }
}
