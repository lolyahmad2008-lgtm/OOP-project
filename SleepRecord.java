package wellbeing;

import java.time.LocalDate;
import model.Trackable;

public class SleepRecord implements Trackable, Reminder {
    public static final double MIN_HOURS = 0;
    public static final double MAX_HOURS = 24;
    public static final double RECOMMENDED_HOURS = 8;

    private final LocalDate date;
    private double hours;
    private int quality;

    public SleepRecord(double hours, int quality) throws InvalidInputException {
        this(LocalDate.now(), hours, quality);
    }

    public SleepRecord(LocalDate date, double hours, int quality) throws InvalidInputException {
        if (date == null || date.isAfter(LocalDate.now())) {
            throw new InvalidInputException("Sleep date cannot be empty or in the future.");
        }
        this.date = date;
        setHours(hours);
        setQuality(quality);
    }

    public LocalDate getDate() {
        return date;
    }

    public double getHours() {
        return hours;
    }

    public void setHours(double hours) throws InvalidInputException {
        if (hours < MIN_HOURS || hours > MAX_HOURS) {
            throw new InvalidInputException("Sleep hours must be between 0 and 24, got: " + hours);
        }
        this.hours = hours;
    }

    public int getQuality() {
        return quality;
    }

    public void setQuality(int quality) throws InvalidInputException {
        if (quality < 1 || quality > 5) {
            throw new InvalidInputException("Sleep quality must be between 1 and 5, got: " + quality);
        }
        this.quality = quality;
    }

    public String getTip() {
        if (hours < 6) {
            return "You slept less than 6 hours, try sleeping earlier.";
        } else if (hours > 10) {
            return "You slept more than 10 hours, try keeping a regular wake-up time.";
        } else if (quality <= 2) {
            return "Your sleep quality was low, avoid screens and caffeine before bed.";
        }
        return "Good sleep! Keep the same routine.";
    }

    @Override
    public double getScore() {
        double hoursScore = Math.max(0, 100 - Math.abs(RECOMMENDED_HOURS - hours) * 15);
        double qualityScore = quality * 20.0;
        return Math.round((hoursScore * 0.7 + qualityScore * 0.3) * 10) / 10.0;
    }

    @Override
    public String getSummary() {
        return String.format("Sleep on %s: %.1f h, quality %d/5 (score %.1f)", date, hours, quality, getScore());
    }

    @Override
    public String getReminderMessage() {
        return getTip();
    }

    @Override
    public boolean needsReminder() {
        return hours < 6 || hours > 10 || quality <= 2;
    }

    @Override
    public String toString() {
        return getSummary();
    }
}
