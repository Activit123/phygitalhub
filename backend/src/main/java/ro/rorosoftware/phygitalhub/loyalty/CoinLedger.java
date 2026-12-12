package ro.rorosoftware.phygitalhub.loyalty;

import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import ro.rorosoftware.phygitalhub.identity.TenantMembership;
import ro.rorosoftware.phygitalhub.identity.TenantMembershipRepository;
import ro.rorosoftware.phygitalhub.tenancy.TenantContext;

/** Acordă monede: actualizează soldul (atomic, în baza de date) și scrie istoricul. */
@Component
public class CoinLedger {

    private final TenantMembershipRepository memberships;
    private final CoinTransactionRepository transactions;

    public CoinLedger(TenantMembershipRepository memberships, CoinTransactionRepository transactions) {
        this.memberships = memberships;
        this.transactions = transactions;
    }

    @Transactional
    public void grant(TenantMembership member, int amount, String reason, UUID staffId) {
        if (amount <= 0) {
            return;
        }
        memberships.addCoins(TenantContext.require(), member.getUserId(), amount);
        transactions.save(new CoinTransaction(member.getUserId(), amount, reason, staffId));
    }

    @Transactional
    public void recordSpend(UUID userId, int amount, String reason) {
        transactions.save(new CoinTransaction(userId, -amount, reason, null));
    }
}
