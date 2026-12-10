package wellbeing;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import model.Trackable;

public class WellbeingTest {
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
