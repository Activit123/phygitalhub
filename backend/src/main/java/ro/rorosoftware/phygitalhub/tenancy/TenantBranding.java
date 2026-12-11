package ro.rorosoftware.phygitalhub.tenancy;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Setările white-label pe care aplicația clientului final le preia automat. */
@Embeddable
public class TenantBranding {

    @Column(name = "app_name", length = 100)
    private String appName;

    @Column(name = "logo_url", length = 500)
    private String logoUrl;

    @Column(name = "primary_color", length = 7)
    private String primaryColor;

    @Column(name = "secondary_color", length = 7)
    private String secondaryColor;

    protected TenantBranding() {
    }

    public TenantBranding(String appName, String logoUrl, String primaryColor, String secondaryColor) {
        this.appName = appName;
        this.logoUrl = logoUrl;
        this.primaryColor = primaryColor;
        this.secondaryColor = secondaryColor;
    }

    public String getAppName() {
        return appName;
    }

    public String getLogoUrl() {
        return logoUrl;
    }

    public String getPrimaryColor() {
        return primaryColor;
    }

    public String getSecondaryColor() {
        return secondaryColor;
    }
}
