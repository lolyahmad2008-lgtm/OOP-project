package wellbeing;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import model.Model.Trackable;

public final class Wellbeing {
    private Wellbeing() {
    }

    public static void main(String[] args) {
        WellbeingTest.main(args);
    }

    public static class InvalidInputException extends Exception {
        public InvalidInputException(String message) {
            super(message);
        }
    }

    public interface Reminder {
        String getReminderMessage();

        default boolean needsReminder() {
            return true;
        }

        default void showReminder() {
            if (needsReminder()) {
                System.out.println("[Reminder] " + getReminderMessage());
            }
        }

        static void showAll(Iterable<? extends Reminder> reminders) {
            for (Reminder r : reminders) {
                r.showReminder();
            }
        }
    }

    public enum Mood {
        VERY_SAD(1, "Talk to a friend or go for a short walk outside."),
        STRESSED(2, "Try 5 minutes of deep breathing and take a break from screens."),
        NEUTRAL(3, "Do something you enjoy today, even something small."),
        HAPPY(4, "Great! Keep up the habits that made today good."),
        EXCELLENT(5, "Amazing day! Write down what went well to remember it.");

        private final int value;
        private final String tip;

        Mood(int value, String tip) {
            this.value = value;
            this.tip = tip;
        }

        public int getValue() {
            return value;
        }

        public String getTip() {
            return tip;
        }

        public double toScore() {
            return value * 20.0;
        }

        public static Mood fromValue(int value) throws InvalidInputException {
            for (Mood mood : values()) {
                if (mood.value == value) {
                    return mood;
                }
            }
            throw new InvalidInputException("Mood must be between 1 and 5, got: " + value);
        }

        public static Mood fromName(String name) throws InvalidInputException {
            if (name == null || name.isBlank()) {
                throw new InvalidInputException("Mood name cannot be empty.");
            }
            try {
                return Mood.valueOf(name.trim().toUpperCase().replace(' ', '_'));
            } catch (IllegalArgumentException e) {
                throw new InvalidInputException("Unknown mood: " + name);
            }
        }
    }

    public static class SleepRecord implements Trackable, Reminder {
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

    public static class MoodEntry implements Trackable, Reminder {
        private final LocalDate date;
        private final Mood mood;
        private final String note;

        public MoodEntry(Mood mood) throws InvalidInputException {
            this(LocalDate.now(), mood, "");
        }

        public MoodEntry(int moodValue, String note) throws InvalidInputException {
            this(LocalDate.now(), Mood.fromValue(moodValue), note);
        }

        public MoodEntry(LocalDate date, Mood mood, String note) throws InvalidInputException {
            if (date == null || date.isAfter(LocalDate.now())) {
                throw new InvalidInputException("Mood date cannot be empty or in the future.");
            }
            if (mood == null) {
                throw new InvalidInputException("Mood cannot be empty.");
            }
            if (note != null && note.length() > 200) {
                throw new InvalidInputException("Note is too long (max 200 characters).");
            }
            this.date = date;
            this.mood = mood;
            this.note = note == null ? "" : note.trim();
        }

        public LocalDate getDate() {
            return date;
        }

        public Mood getMood() {
            return mood;
        }

        public String getNote() {
            return note;
        }

        @Override
        public double getScore() {
            return mood.toScore();
        }

        @Override
        public String getSummary() {
            String text = String.format("Mood on %s: %s (%d/5)", date, mood, mood.getValue());
            return note.isEmpty() ? text : text + " - \"" + note + "\"";
        }

        @Override
        public String getReminderMessage() {
            return mood.getTip();
        }

        @Override
        public boolean needsReminder() {
            return mood.getValue() <= 2;
        }

        @Override
        public String toString() {
            return getSummary();
        }
    }

    public static class WellbeingTest {
        public static void main(String[] args) {
            List<Trackable> items = new ArrayList<>();
            List<Reminder> reminders = new ArrayList<>();

            try {
                SleepRecord s1 = new SleepRecord(5.5, 3);
                SleepRecord s2 = new SleepRecord(LocalDate.now().minusDays(1), 8, 4);
                MoodEntry m1 = new MoodEntry(Mood.STRESSED);
                MoodEntry m2 = new MoodEntry(4, "Finished my OOP project");

                items.add(s1);
                items.add(s2);
                items.add(m1);
                items.add(m2);
                reminders.add(s1);
                reminders.add(s2);
                reminders.add(m1);
                reminders.add(m2);
            } catch (InvalidInputException e) {
                System.out.println("Error: " + e.getMessage());
            }

            System.out.println("=== Report ===");
            double total = 0;
            for (Trackable t : items) {
                System.out.println(t.getSummary());
                total += t.getScore();
            }
            if (!items.isEmpty()) {
                System.out.printf("Average well-being score: %.1f%n", total / items.size());
            }

            System.out.println("\n=== Tips ===");
            Reminder.showAll(reminders);

            System.out.println("\n=== Validation tests ===");
            testInvalid(() -> new SleepRecord(-2, 3));
            testInvalid(() -> new SleepRecord(30, 3));
            testInvalid(() -> new SleepRecord(7, 9));
            testInvalid(() -> new MoodEntry(7, "oops"));
            testInvalid(() -> new SleepRecord(LocalDate.now().plusDays(3), 7, 3));
            testInvalid(() -> Mood.fromName("angry"));

            System.out.println("\n=== Enter your own data ===");
            Scanner sc = new Scanner(System.in);
            try {
                System.out.print("Hours slept: ");
                double hours = Double.parseDouble(sc.nextLine());
                System.out.print("Sleep quality (1-5): ");
                int quality = Integer.parseInt(sc.nextLine());
                System.out.print("Mood (1-5): ");
                int moodValue = Integer.parseInt(sc.nextLine());

                SleepRecord sleep = new SleepRecord(hours, quality);
                MoodEntry mood = new MoodEntry(moodValue, "");
                System.out.println(sleep.getSummary());
                System.out.println("Tip: " + sleep.getTip());
                System.out.println(mood.getSummary());
                System.out.println("Tip: " + mood.getMood().getTip());
            } catch (NumberFormatException e) {
                System.out.println("Error: please enter numbers only.");
            } catch (InvalidInputException e) {
                System.out.println("Error: " + e.getMessage());
            } catch (Exception e) {
                System.out.println("No input given.");
            } finally {
                sc.close();
                System.out.println("Done testing Part 4.");
            }
        }

        interface Action {
            void run() throws InvalidInputException;
        }

        private static void testInvalid(Action action) {
            try {
                action.run();
                System.out.println("Accepted (unexpected)");
            } catch (InvalidInputException e) {
                System.out.println("Rejected: " + e.getMessage());
            }
        }
    }
}
