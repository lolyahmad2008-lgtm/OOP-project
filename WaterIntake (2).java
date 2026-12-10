package nutrition;

import model.Trackable;
import wellbeing.Reminder;

/** Tracks glasses of water drunk against a daily target. */
public class WaterIntake implements Trackable, Reminder {
    private final int targetGlasses;
    private int glasses;

    public WaterIntake(int targetGlasses) {
        if (targetGlasses <= 0)
            throw new IllegalArgumentException("Target glasses must be positive");
        this.targetGlasses = targetGlasses;
    }

    public void addGlass() {
        glasses++;
    }

    // Overloaded: add several glasses at once
    public void addGlass(int count) {
        if (count <= 0)
            throw new IllegalArgumentException("Glass count must be positive");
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
