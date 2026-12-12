package ro.rorosoftware.phygitalhub.identity;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import ro.rorosoftware.phygitalhub.tenancy.TenantContext;

@RestController
public class AuthController {

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
    }

    public record RegisterRequest(@NotBlank @Email @Size(max = 254) String email,
                                  @NotBlank @Size(min = 8, max = 100) String password,
                                  @Size(max = 100) String displayName) {
    }

    public record UserResponse(UUID id, String email, String displayName, boolean platformAdmin) {
        static UserResponse from(User u) {
            return new UserResponse(u.getId(), u.getEmail(), u.getDisplayName(), u.isPlatformAdmin());
        }
    }

    public record TokenResponse(String token, Instant expiresAt, UserResponse user) {
    }

    public record MeResponse(UserResponse user, MembershipRole role) {
    }

    private final IdentityService identity;
    private final JwtService jwt;
    private final UserRepository users;
    private final TenantAccess tenantAccess;

    public AuthController(IdentityService identity, JwtService jwt, UserRepository users, TenantAccess tenantAccess) {
        this.identity = identity;
        this.jwt = jwt;
        this.users = users;
        this.tenantAccess = tenantAccess;
    }

    /** Login global: același cont funcționează la toate firmele unde are acces. */
    @PostMapping("/api/auth/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        User user = identity.authenticate(request.email(), request.password())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Email sau parolă greșită"));
        JwtService.IssuedToken token = jwt.issue(user);
        return new TokenResponse(token.token(), token.expiresAt(), UserResponse.from(user));
    }

    /** Înregistrare ca client al firmei curente (tenantul vine din subdomeniu sau X-Tenant). */
    @PostMapping("/api/register")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse register(@Valid @RequestBody RegisterRequest request) {
        TenantContext.require();
        if (!tenantAccess.tenantActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Firma nu primește clienți noi momentan");
        }
        User user = identity.registerCustomer(request.email(), request.password(), request.displayName());
        JwtService.IssuedToken token = jwt.issue(user);
        return new TokenResponse(token.token(), token.expiresAt(), UserResponse.from(user));
    }

    /** Cine sunt și ce rol am în firma curentă (null = niciun acces). */
    @GetMapping("/api/me")
    public MeResponse me() {
        User user = CurrentUser.id().flatMap(users::findById)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        return new MeResponse(UserResponse.from(user), tenantAccess.currentRole().orElse(null));
    }
}
