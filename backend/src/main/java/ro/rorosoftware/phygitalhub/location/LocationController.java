package ro.rorosoftware.phygitalhub.location;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Locațiile tenantului curent. Nu filtrează nimic manual după tenant: Hibernate o face prin
 * {@code @TenantId}. Le vede orice membru al firmei; le creează doar administratorul ei.
 */
@RestController
@RequestMapping("/api/locations")
public class LocationController {

    public record CreateLocationRequest(@NotBlank @Size(max = 200) String name, @Size(max = 500) String address) {
    }

    public record LocationResponse(UUID id, String name, String address, Instant createdAt) {
        static LocationResponse from(Location l) {
            return new LocationResponse(l.getId(), l.getName(), l.getAddress(), l.getCreatedAt());
        }
    }

    private final LocationRepository locations;

    private final ro.rorosoftware.phygitalhub.subscription.TenantSettingsService settings;

    public LocationController(LocationRepository locations,
                              ro.rorosoftware.phygitalhub.subscription.TenantSettingsService settings) {
        this.locations = locations;
        this.settings = settings;
    }

    @GetMapping
    @PreAuthorize("@tenantAccess.isMember()")
    @Transactional(readOnly = true)
    public List<LocationResponse> list() {
        return locations.findAll(Sort.by("name")).stream().map(LocationResponse::from).toList();
    }

    @PostMapping
    @PreAuthorize("@tenantAccess.hasRole('OWNER')")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public LocationResponse create(@Valid @RequestBody CreateLocationRequest request) {
        settings.checkLocationLimit();
        return LocationResponse.from(locations.save(new Location(request.name(), request.address())));
    }
}
