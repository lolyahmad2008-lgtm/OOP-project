package activities;

import java.time.LocalDate;

public class StrengthTraining extends Activity {
    private ActivityIntensity intensity;

    public StrengthTraining(int durationMinutes, ActivityIntensity intensity, LocalDate date) {
        super("Strength Training", durationMinutes, date);
        setIntensity(intensity);
    }

    public StrengthTraining(int durationMinutes, ActivityIntensity intensity) {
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
            case LIGHT:    return 3.5;
            case MODERATE: return 5.0;
            default:       return 6.0;
        }
    }

    @Override
    public String toString() {
        return super.toString() + ", Intensity: " + intensity;
    }

    @Override
    public boolean equals(Object obj) {
        if (!super.equals(obj)) return false;
        return intensity == ((StrengthTraining) obj).intensity;
    }
}
