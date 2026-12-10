package activities;

import java.time.LocalDate;
import model.Gender;
import model.UnitSystem;
import model.User;

public class ActivityDemo {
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
