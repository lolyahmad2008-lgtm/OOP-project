package wellbeing;

import java.time.LocalDate;
import model.Trackable;

public class MoodEntry implements Trackable, Reminder {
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
