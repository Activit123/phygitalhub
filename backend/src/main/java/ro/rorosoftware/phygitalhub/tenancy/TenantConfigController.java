package ro.rorosoftware.phygitalhub.tenancy;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import ro.rorosoftware.phygitalhub.tenancy.TenantDtos.TenantConfigResponse;

/** Configurația publică a tenantului curent: branding și module active, pentru aplicația white-label. */
@RestController
public class TenantConfigController {

    private final TenantService service;

    public TenantConfigController(TenantService service) {
        this.service = service;
    }

    @GetMapping("/api/tenant/config")
    public TenantConfigResponse config() {
        return TenantConfigResponse.from(service.current());
    }
}
