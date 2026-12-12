package ro.rorosoftware.phygitalhub.gamification;

/** Cum avansează un quest. Doar MANUAL se avansează din butonul de la casă; restul, din bonuri. */
public enum QuestCriterion {
    MANUAL,
    VISITS,
    SPEND_RON,
    RECEIPT_MIN_RON;

    /** Cât avansează un bon de {@code ron} lei la un quest cu acest criteriu. */
    int stepFor(int ron, Integer minRon) {
        return switch (this) {
            case MANUAL -> 0;
            case VISITS -> 1;
            case SPEND_RON -> ron;
            case RECEIPT_MIN_RON -> minRon != null && ron >= minRon ? 1 : 0;
        };
    }
}
