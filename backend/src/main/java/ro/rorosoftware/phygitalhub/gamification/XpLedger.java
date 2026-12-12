package ro.rorosoftware.phygitalhub.gamification;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import ro.rorosoftware.phygitalhub.identity.TenantMembership;
import ro.rorosoftware.phygitalhub.identity.TenantMembershipRepository;
import ro.rorosoftware.phygitalhub.tenancy.TenantContext;

/** Acordă XP: actualizează totalul clientului și scrie istoricul (pentru clasamentul lunii). */
@Component
public class XpLedger {

    private final TenantMembershipRepository memberships;
    private final XpEventRepository events;

    public XpLedger(TenantMembershipRepository memberships, XpEventRepository events) {
        this.memberships = memberships;
        this.events = events;
    }

    @Transactional
    public void award(TenantMembership member, int amount, String reason) {
        if (amount <= 0) {
            return;
        }
        memberships.addXp(TenantContext.require(), member.getUserId(), amount);
        events.save(new XpEvent(member.getUserId(), amount, reason));
    }
}
