package ro.rorosoftware.phygitalhub.members;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import ro.rorosoftware.phygitalhub.gamification.GamificationService;
import ro.rorosoftware.phygitalhub.gamification.GamificationService.QuestView;
import ro.rorosoftware.phygitalhub.identity.TenantAccess;
import ro.rorosoftware.phygitalhub.identity.TenantMembership;
import ro.rorosoftware.phygitalhub.members.MemberService.MemberProfile;

@RestController
public class MembersController {

    public record StaffMemberView(MemberProfile member, List<QuestView> quests) {
    }

    private final MemberService members;
    private final GamificationService gamification;
    private final TenantAccess access;

    public MembersController(MemberService members, GamificationService gamification, TenantAccess access) {
        this.members = members;
        this.gamification = gamification;
        this.access = access;
    }

    /** Profilul meu în firma curentă (aplicația clienților): cod de membru, monede, nivel. */
    @GetMapping("/api/app/me")
    @PreAuthorize("@tenantAccess.isMember()")
    public MemberProfile me() {
        return members.profile(members.currentMembership());
    }

    /** Intră ca client la firma curentă cu un cont deja existent. */
    @PostMapping("/api/app/join")
    @PreAuthorize("isAuthenticated()")
    public MemberProfile join() {
        return members.profile(members.join());
    }

    /** Clienții firmei, după XP (dashboard). */
    @GetMapping("/api/members")
    @PreAuthorize("@tenantAccess.hasRole('OWNER','STAFF')")
    public List<MemberProfile> customers() {
        return members.customers();
    }

    /** Casa: clientul după codul de pe cardul lui, cu questurile active. */
    @GetMapping("/api/staff/members/{code}")
    @PreAuthorize("@tenantAccess.hasRole('OWNER','STAFF')")
    public StaffMemberView byCode(@PathVariable String code) {
        TenantMembership m = members.byCode(code);
        List<QuestView> quests = access.moduleEnabled("GAMIFICATION") ? gamification.questsFor(m.getUserId()) : List.of();
        return new StaffMemberView(members.profile(m), quests);
    }
}
