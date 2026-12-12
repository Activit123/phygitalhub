package ro.rorosoftware.phygitalhub.subscription;

import java.util.List;
import java.util.Set;

import ro.rorosoftware.phygitalhub.tenancy.PlatformModule;
import ro.rorosoftware.phygitalhub.tenancy.SubscriptionPlan;

/** Un plan, așa cum îl afișează dashboard-ul (pagina Abonament) și hub-ul de admin. */
public record PlanInfo(SubscriptionPlan plan, String label, int priceEurPerLocation, boolean priceFrom,
                       Integer maxLocations, Integer maxStaff, Set<PlatformModule> modules, List<String> features) {

    public static PlanInfo of(SubscriptionPlan p) {
        return new PlanInfo(p, p.label(), p.priceEurPerLocation(), p.priceFrom(), p.maxLocations(), p.maxStaff(),
                p.modules(), p.features());
    }

    public static List<PlanInfo> all() {
        return java.util.Arrays.stream(SubscriptionPlan.values()).map(PlanInfo::of).toList();
    }
}
