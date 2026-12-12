package ro.rorosoftware.phygitalhub.gamification;

import java.time.LocalDate;
import java.time.temporal.IsoFields;

/** La ce interval pornește progresul de la zero. Cheia identifică intervalul curent (ora României). */
public enum QuestPeriod {
    ONCE,
    WEEKLY,
    MONTHLY;

    String keyFor(LocalDate day) {
        return switch (this) {
            case ONCE -> "ONCE";
            case WEEKLY -> "%d-W%02d".formatted(day.get(IsoFields.WEEK_BASED_YEAR), day.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
            case MONTHLY -> "%d-%02d".formatted(day.getYear(), day.getMonthValue());
        };
    }
}
