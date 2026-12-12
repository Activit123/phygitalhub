package ro.rorosoftware.phygitalhub.tenancy;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ro.rorosoftware.phygitalhub.tenancy.TenantDtos.CreateTenantRequest;
import ro.rorosoftware.phygitalhub.tenancy.TenantDtos.TenantResponse;

/** Operațiuni ale echipei PhygitalHub asupra firmelor client (doar administratori de platformă, vezi SecurityConfig). */
@RestController
@RequestMapping("/api/platform/tenants")
public class PlatformTenantController {

    private final TenantService service;
    private final TenantOnboarding onboarding;

    public PlatformTenantController(TenantService service, TenantOnboarding onboarding) {
        this.service = service;
        this.onboarding = onboarding;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TenantResponse create(@Valid @RequestBody CreateTenantRequest request) {
        return TenantResponse.from(onboarding.createWithOwner(request));
    }

    @GetMapping
    public List<TenantResponse> list() {
        return service.findAll().stream().map(TenantResponse::from).toList();
    }
}
