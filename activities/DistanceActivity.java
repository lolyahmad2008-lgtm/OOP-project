package activities;

import java.time.LocalDate;

/** Base class for activities measured by distance (running, walking, cycling). */
public abstract class DistanceActivity extends Activity {
    private double distanceKm;

    public DistanceActivity(String name, int durationMinutes, double distanceKm, LocalDate date) {
        super(name, durationMinutes, date);
        setDistanceKm(distanceKm);
    }

    public DistanceActivity(String name, int durationMinutes, double distanceKm) {
        this(name, durationMinutes, distanceKm, LocalDate.now());
    }

    public double getDistanceKm() { return distanceKm; }
    public void setDistanceKm(double distanceKm) {
        if (distanceKm <= 0) {
            throw new IllegalArgumentException("Distance must be positive.");
        }
        this.distanceKm = distanceKm;
    }

    public double getAverageSpeedKmh() {
        return distanceKm / (getDurationMinutes() / 60.0);
    }

    @Override
    public String toString() {
        return super.toString() + String.format(", Distance: %.2f km, Speed: %.1f km/h",
                distanceKm, getAverageSpeedKmh());
    }

    @Override
    public boolean equals(Object obj) {
        if (!super.equals(obj)) return false;
        DistanceActivity other = (DistanceActivity) obj;
        return Double.compare(distanceKm, other.distanceKm) == 0;
    }
}
