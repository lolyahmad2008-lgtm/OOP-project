package activities;

import java.time.LocalDate;

public class Cycling extends DistanceActivity {
    public Cycling(int durationMinutes, double distanceKm, LocalDate date) {
        super("Cycling", durationMinutes, distanceKm, date);
    }

    public Cycling(int durationMinutes, double distanceKm) {
        super("Cycling", durationMinutes, distanceKm);
    }

    @Override
    public double getMET() {
        double speed = getAverageSpeedKmh();
        if (speed < 16) return 4.0;
        else if (speed < 19) return 6.8;
        else if (speed < 22) return 8.0;
        else return 10.0;
    }
}
