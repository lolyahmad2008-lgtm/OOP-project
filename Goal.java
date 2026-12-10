package app;

import java.util.function.DoubleSupplier;
import model.Trackable;

public class Goal implements Trackable, Comparable<Goal> {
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
        if (type == null)
            throw new IllegalArgumentException("Goal type is required");
        if (progress == null)
            throw new IllegalArgumentException("Progress source is required");
        this.type = type;
        this.progress = progress;
        setTarget(target);
    }

    public Type getType() { return type; }
    public double getTarget() { return target; }

    public void setTarget(double target) {
        if (target <= 0)
            throw new IllegalArgumentException("Goal target must be positive");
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
