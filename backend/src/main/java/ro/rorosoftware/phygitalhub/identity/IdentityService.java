package ro.rorosoftware.phygitalhub.identity;

import java.util.Optional;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import ro.rorosoftware.phygitalhub.tenancy.TenantContext;

@Service
public class IdentityService {


    private final UserRepository users;
    private final TenantMembershipRepository memberships;
    private final PasswordEncoder passwordEncoder;
    private final TransactionTemplate newTx;
    /** Hash folosit când emailul nu există, ca timpul de răspuns să nu dezvăluie ce conturi există. */
    private final String dummyHash;

    public IdentityService(UserRepository users, TenantMembershipRepository memberships,
                           PasswordEncoder passwordEncoder, PlatformTransactionManager txManager) {
        this.users = users;
        this.memberships = memberships;
        this.passwordEncoder = passwordEncoder;
        this.newTx = new TransactionTemplate(txManager);
        this.newTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional(readOnly = true)
    public Optional<User> authenticate(String email, String password) {
        Optional<User> user = users.findByEmail(User.normalizeEmail(email));
        String hash = user.map(User::getPasswordHash).orElse(dummyHash);
        boolean ok = passwordEncoder.matches(password, hash);
        return ok ? user : Optional.empty();
    }

    @Transactional
    public User createUser(String email, String password, String displayName, boolean platformAdmin) {
        if (users.findByEmail(User.normalizeEmail(email)).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Există deja un cont cu acest email");
        }
        return users.save(new User(email, passwordEncoder.encode(password), displayName, platformAdmin));
    }

    /**
     * Adaugă un utilizator într-o firmă anume, din afara contextului ei (ex. echipa platformei creează
     * administratorul unei firme noi). Rulează într-o tranzacție nouă, cu tenantul setat, ca @TenantId să
     * completeze firma corectă.
     */
    public TenantMembership addMember(UUID tenantId, UUID userId, MembershipRole role) {
        UUID previous = TenantContext.get().orElse(null);
        TenantContext.set(tenantId);
        try {
            return newTx.execute(status -> memberships.findByUserId(userId)
                    .orElseGet(() -> memberships.save(new TenantMembership(userId, role))));
        } finally {
            if (previous == null) {
                TenantContext.clear();
            } else {
                TenantContext.set(previous);
            }
        }
    }

    /** Înregistrare client în firma curentă (din aplicația white-label). */
    @Transactional
    public User registerCustomer(String email, String password, String displayName) {
        User user = createUser(email, password, displayName, false);
        memberships.save(new TenantMembership(user.getId(), MembershipRole.CUSTOMER));
        return user;
    }
}
