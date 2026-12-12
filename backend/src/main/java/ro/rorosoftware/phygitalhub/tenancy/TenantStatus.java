package ro.rorosoftware.phygitalhub.tenancy;

public enum TenantStatus {
    /** Cont nou, în configurare (onboarding B2B). */
    PENDING,
    ACTIVE,
    /** Abonament oprit: aplicația clientului final nu mai răspunde. */
    SUSPENDED
}
