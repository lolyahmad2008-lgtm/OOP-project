package wellbeing;

public interface Reminder {
    String getReminderMessage();

    default boolean needsReminder() {
        return true;
    }

    default void showReminder() {
        if (needsReminder()) {
            System.out.println("[Reminder] " + getReminderMessage());
        }
    }

    static void showAll(Iterable<? extends Reminder> reminders) {
        for (Reminder r : reminders) {
            r.showReminder();
        }
    }
}
