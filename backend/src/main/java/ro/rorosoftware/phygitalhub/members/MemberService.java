package ro.rorosoftware.phygitalhub.members;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import ro.rorosoftware.phygitalhub.gamification.Levels;
import ro.rorosoftware.phygitalhub.identity.Codes;
import ro.rorosoftware.phygitalhub.identity.CurrentUser;
import ro.rorosoftware.phygitalhub.identity.MembershipRole;
import ro.rorosoftware.phygitalhub.identity.TenantMembership;
import ro.rorosoftware.phygitalhub.identity.TenantMembershipRepository;
import ro.rorosoftware.phygitalhub.identity.User;
import ro.rorosoftware.phygitalhub.identity.UserRepository;

@Service
public class MemberService {

    public record MemberProfile(UUID userId, String displayName, String email, MembershipRole role, String memberCode,
                                int coins, Levels.LevelInfo level) {
    }

    private final TenantMembershipRepository memberships;
    private final UserRepository users;

    public MemberService(TenantMembershipRepository memberships, UserRepository users) {
        this.memberships = memberships;
        this.users = users;
    }

    public static String displayName(User user) {
        if (user.getDisplayName() != null && !user.getDisplayName().isBlank()) {
            return user.getDisplayName();
        }
        String email = user.getEmail();
        return email.substring(0, email.indexOf('@'));
    }

    /** Contul utilizatorului curent în firma curentă (404 dacă nu e membru, ex. admin de platformă). */
    /** Un cont existent (de la altă firmă) devine client și aici; dacă e deja membru, rămâne cum e. */
    @Transactional
    public TenantMembership join() {
        UUID userId = CurrentUser.id().orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        return memberships.findByUserId(userId)
                .orElseGet(() -> memberships.save(new TenantMembership(userId, MembershipRole.CUSTOMER)));
    }

    @Transactional(readOnly = true)
    public TenantMembership currentMembership() {
        UUID userId = CurrentUser.id().orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        return memberships.findByUserId(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nu ai cont de client la această firmă"));
    }

    @Transactional(readOnly = true)
    public TenantMembership byCode(String code) {
        return memberships.findByMemberCode(Codes.normalize(code))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nu există client cu acest cod"));
    }

    @Transactional(readOnly = true)
    public MemberProfile profile(TenantMembership m) {
        User user = users.findById(m.getUserId()).orElseThrow();
        return new MemberProfile(user.getId(), displayName(user), user.getEmail(), m.getRole(), m.getMemberCode(),
                m.getCoins(), Levels.info(m.getXp()));
    }

    @Transactional(readOnly = true)
    public List<MemberProfile> customers() {
        List<TenantMembership> list = memberships.findTop200ByRoleOrderByXpDesc(MembershipRole.CUSTOMER);
        Map<UUID, User> byId = users.findAllById(list.stream().map(TenantMembership::getUserId).toList()).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        return list.stream().map(m -> {
            User u = byId.get(m.getUserId());
            return new MemberProfile(u.getId(), displayName(u), u.getEmail(), m.getRole(), m.getMemberCode(),
                    m.getCoins(), Levels.info(m.getXp()));
        }).toList();
    }

    @Transactional(readOnly = true)
    public Map<UUID, String> displayNames(List<UUID> userIds) {
        return users.findAllById(userIds).stream().collect(Collectors.toMap(User::getId, MemberService::displayName));
    }
}
