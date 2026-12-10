package wellbeing;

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
