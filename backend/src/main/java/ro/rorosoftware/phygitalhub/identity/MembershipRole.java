package ro.rorosoftware.phygitalhub.identity;

/** Rolul unui utilizator într-o firmă. */
public enum MembershipRole {
    /** Administratorul firmei: branding, locații, personal, programe. */
    OWNER,
    /** Personalul din locație: scanează coduri, confirmă comenzi. */
    STAFF,
    /** Clientul final, din aplicația white-label. */
    CUSTOMER
}
