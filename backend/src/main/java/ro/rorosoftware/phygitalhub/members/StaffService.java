package ro.rorosoftware.phygitalhub.members;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import ro.rorosoftware.phygitalhub.identity.CurrentUser;
import ro.rorosoftware.phygitalhub.identity.IdentityService;
import ro.rorosoftware.phygitalhub.identity.MembershipRole;
import ro.rorosoftware.phygitalhub.identity.TenantMembership;
import ro.rorosoftware.phygitalhub.identity.TenantMembershipRepository;
import ro.rorosoftware.phygitalhub.identity.User;
import ro.rorosoftware.phygitalhub.identity.UserRepository;
import ro.rorosoftware.phygitalhub.subscription.TenantSettingsService;

/** Conturile echipei firmei: patroni și personal (casă). */
@Service
public class StaffService {

    public record StaffView(UUID userId, String email, String displayName, MembershipRole role, java.time.Instant since) {
    }

    private final TenantMembershipRepository memberships;
    private final UserRepository users;
    private final IdentityService identity;
    private final TenantSettingsService settings;

    public StaffService(TenantMembershipRepository memberships, UserRepository users, IdentityService identity,
                        TenantSettingsService settings) {
        this.memberships = memberships;
        this.users = users;
        this.identity = identity;
        this.settings = settings;
    }

    @Transactional(readOnly = true)
    public List<StaffView> list() {
        List<TenantMembership> team = memberships.findByRoleInOrderByCreatedAtAsc(EnumSet.of(MembershipRole.OWNER, MembershipRole.STAFF));
        Map<UUID, User> byId = users.findAllById(team.stream().map(TenantMembership::getUserId).toList()).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        return team.stream().map(m -> {
            User u = byId.get(m.getUserId());
            return new StaffView(m.getUserId(), u == null ? "?" : u.getEmail(), u == null ? null : u.getDisplayName(),
                    m.getRole(), m.getCreatedAt());
        }).toList();
    }

    /**
     * Adaugă un om în echipă. Cont nou dacă emailul nu există (parola e obligatorie); un client existent
     * al firmei nu poate fi transformat în personal (are monede și istoric de client).
     */
    @Transactional
    public StaffView add(String email, String password, String displayName, MembershipRole role) {
        if (role == MembershipRole.CUSTOMER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rol invalid");
        }
        if (role == MembershipRole.STAFF) {
            settings.checkStaffLimit();
        }
        User user = users.findByEmail(User.normalizeEmail(email)).orElse(null);
        if (user == null) {
            if (password == null || password.length() < 8) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Pentru un cont nou pune o parolă de minim 8 caractere");
            }
            user = identity.createUser(email, password, displayName, false);
        }
        if (memberships.findByUserId(user.getId()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Contul face deja parte din firmă");
        }
        TenantMembership m = memberships.save(new TenantMembership(user.getId(), role));
        return new StaffView(user.getId(), user.getEmail(), user.getDisplayName(), role, m.getCreatedAt());
    }

    @Transactional
    public void remove(UUID userId) {
        if (CurrentUser.id().map(userId::equals).orElse(false)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nu te poți scoate singur din echipă");
        }
        TenantMembership m = memberships.findByUserId(userId)
                .filter(x -> x.getRole() != MembershipRole.CUSTOMER)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (m.getRole() == MembershipRole.OWNER && memberships.countByRole(MembershipRole.OWNER) <= 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Firma trebuie să rămână cu cel puțin un patron");
        }
        memberships.delete(m);
    }
}
