package activities;

import java.time.LocalDate;

public class Walking extends DistanceActivity {
    public Walking(int durationMinutes, double distanceKm, LocalDate date) {
        super("Walking", durationMinutes, distanceKm, date);
    }

    public Walking(int durationMinutes, double distanceKm) {
        super("Walking", durationMinutes, distanceKm);
    }

    @Override
    public double getMET() {
        double speed = getAverageSpeedKmh();
        if (speed < 4) return 2.8;
        else if (speed < 5.5) return 3.5;
        else return 4.3;
    }
}
