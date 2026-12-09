package activities;

import java.time.LocalDate;

public class Running extends DistanceActivity {
    public Running(int durationMinutes, double distanceKm, LocalDate date) {
        super("Running", durationMinutes, distanceKm, date);
    }

    public Running(int durationMinutes, double distanceKm) {
        super("Running", durationMinutes, distanceKm);
    }

    @Override
    public double getMET() {
        double speed = getAverageSpeedKmh();
        if (speed < 8) return 8.3;
        else if (speed < 10) return 9.8;
        else if (speed < 12) return 11.0;
        else return 11.8;
    }
}
