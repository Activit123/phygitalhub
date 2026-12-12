package ro.rorosoftware.phygitalhub.tenancy;

import static ro.rorosoftware.phygitalhub.tenancy.PlatformModule.AI_RECOMMENDATIONS;
import static ro.rorosoftware.phygitalhub.tenancy.PlatformModule.ESCAPE_ROOM;
import static ro.rorosoftware.phygitalhub.tenancy.PlatformModule.GAMIFICATION;
import static ro.rorosoftware.phygitalhub.tenancy.PlatformModule.LOYALTY;
import static ro.rorosoftware.phygitalhub.tenancy.PlatformModule.MENU_ORDERS;
import static ro.rorosoftware.phygitalhub.tenancy.PlatformModule.SMART_LOCKERS;
import static ro.rorosoftware.phygitalhub.tenancy.PlatformModule.SMART_TABLES;
import static ro.rorosoftware.phygitalhub.tenancy.PlatformModule.XR;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Abonamentele SaaS. Aici e singurul loc unde se definește ce include fiecare plan: modulele pe care firma
 * și le poate activa singură, limitele și prețul afișat. Echipa platformei poate acorda module în plus
 * (oferte personalizate); firma nu.
 * Valori propuse 2026-12-12, de confirmat comercial.
 */
public enum SubscriptionPlan {
    STARTER("Starter", 100, false, 1, 3, EnumSet.of(LOYALTY, GAMIFICATION),
            List.of("Loialitate: monede și premii", "Gamificare: niveluri, quest-uri, clasament",
                    "Aplicație cu numele și culorile firmei", "1 locație, 3 conturi de personal")),
    PRO("Pro", 250, false, 5, null, EnumSet.of(LOYALTY, GAMIFICATION, MENU_ORDERS, AI_RECOMMENDATIONS),
            List.of("Tot din Starter", "Meniu și comenzi", "Recomandări AI (cross-sell)",
                    "Până la 5 locații, personal nelimitat")),
    ENTERPRISE("Enterprise", 500, true, null, null, EnumSet.allOf(PlatformModule.class),
            List.of("Tot din Pro", "Mese smart, lockere smart", "Realitate virtuală, escape room",
                    "Locații nelimitate, domeniu propriu, suport prioritar"));

    private final String label;
    private final int priceEurPerLocation;
    private final boolean priceFrom;
    private final Integer maxLocations;
    private final Integer maxStaff;
    private final Set<PlatformModule> modules;
    private final List<String> features;

    SubscriptionPlan(String label, int priceEurPerLocation, boolean priceFrom, Integer maxLocations, Integer maxStaff,
                     Set<PlatformModule> modules, List<String> features) {
        this.label = label;
        this.priceEurPerLocation = priceEurPerLocation;
        this.priceFrom = priceFrom;
        this.maxLocations = maxLocations;
        this.maxStaff = maxStaff;
        this.modules = modules;
        this.features = features;
    }

    public String label() {
        return label;
    }

    public int priceEurPerLocation() {
        return priceEurPerLocation;
    }

    public boolean priceFrom() {
        return priceFrom;
    }

    /** null = nelimitat */
    public Integer maxLocations() {
        return maxLocations;
    }

    /** null = nelimitat */
    public Integer maxStaff() {
        return maxStaff;
    }

    public Set<PlatformModule> modules() {
        return EnumSet.copyOf(modules);
    }

    public List<String> features() {
        return features;
    }

    public boolean includes(PlatformModule m) {
        return modules.contains(m);
    }
}
