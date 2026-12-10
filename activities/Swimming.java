package activities;

import java.time.LocalDate;

public class Swimming extends Activity {
    private ActivityIntensity intensity;

    public Swimming(int durationMinutes, ActivityIntensity intensity, LocalDate date) {
        super("Swimming", durationMinutes, date);
        setIntensity(intensity);
    }

    public Swimming(int durationMinutes, ActivityIntensity intensity) {
        this(durationMinutes, intensity, LocalDate.now());
    }

    public ActivityIntensity getIntensity() { return intensity; }
    public void setIntensity(ActivityIntensity intensity) {
        if (intensity == null) {
            throw new IllegalArgumentException("Intensity can't be null.");
        }
        this.intensity = intensity;
    }

    @Override
    public double getMET() {
        switch (intensity) {
            case LIGHT:    return 6.0;
            case MODERATE: return 8.0;
            default:       return 10.0;
        }
    }

    @Override
    public String toString() {
        return super.toString() + ", Intensity: " + intensity;
    }

    @Override
    public boolean equals(Object obj) {
        if (!super.equals(obj)) return false;
        return intensity == ((Swimming) obj).intensity;
    }
}
