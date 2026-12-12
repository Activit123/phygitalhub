package ro.rorosoftware.phygitalhub.tenancy;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class TenantDtos {

    private TenantDtos() {
    }

    private static final String COLOR = "^#[0-9a-fA-F]{6}$";

    public record BrandingRequest(
            @Size(max = 100) String appName,
            @Size(max = 500) String logoUrl,
            @Pattern(regexp = COLOR) String primaryColor,
            @Pattern(regexp = COLOR) String secondaryColor) {
    }

    /**
     * Administratorul firmei. Dacă emailul are deja cont, contul existent primește rolul OWNER
     * și parola e ignorată; altfel se creează un cont nou cu parola dată.
     */
    public record OwnerRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @Size(min = 8, max = 100) String password,
            @Size(max = 100) String displayName) {
    }

    public record CreateTenantRequest(
            @NotBlank @Pattern(regexp = "^[a-z0-9](?:[a-z0-9-]{1,61}[a-z0-9])?$") String slug,
            @NotBlank @Size(max = 200) String name,
            @NotNull SubscriptionPlan plan,
            @Valid BrandingRequest branding,
            Set<PlatformModule> modules,
            @Valid OwnerRequest owner) {
    }

    public record BrandingResponse(String appName, String logoUrl, String primaryColor, String secondaryColor) {
        static BrandingResponse from(TenantBranding b) {
            return b == null ? new BrandingResponse(null, null, null, null)
                    : new BrandingResponse(b.getAppName(), b.getLogoUrl(), b.getPrimaryColor(), b.getSecondaryColor());
        }
    }

    /** Vederea internă (echipa platformei). */
    public record TenantResponse(UUID id, String slug, String name, TenantStatus status, SubscriptionPlan plan,
                                 BrandingResponse branding, Set<PlatformModule> modules) {
        public static TenantResponse from(Tenant t) {
            return new TenantResponse(t.getId(), t.getSlug(), t.getName(), t.getStatus(), t.getPlan(),
                    BrandingResponse.from(t.getBranding()), t.getModules());
        }
    }

    /** Ce citește public aplicația white-label la pornire: fără id-uri interne sau plan. */
    public record TenantConfigResponse(String slug, String name, BrandingResponse branding,
                                       Set<PlatformModule> modules, boolean active) {
        static TenantConfigResponse from(Tenant t) {
            return new TenantConfigResponse(t.getSlug(), t.getName(), BrandingResponse.from(t.getBranding()),
                    t.isActive() ? t.getModules() : Set.of(), t.isActive());
        }
    }
}
