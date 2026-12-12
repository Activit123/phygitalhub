package ro.rorosoftware.phygitalhub;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import ro.rorosoftware.phygitalhub.location.Location;
import ro.rorosoftware.phygitalhub.location.LocationRepository;
import ro.rorosoftware.phygitalhub.tenancy.SubscriptionPlan;
import ro.rorosoftware.phygitalhub.tenancy.Tenant;
import ro.rorosoftware.phygitalhub.tenancy.TenantBranding;
import ro.rorosoftware.phygitalhub.tenancy.TenantContext;
import ro.rorosoftware.phygitalhub.tenancy.TenantRepository;

/**
 * Verifică Row-Level Security pe un PostgreSQL real (rulează doar unde există Docker, ex. în CI).
 * Aplicația se conectează cu un utilizator obișnuit (nu superuser), ca politicile să se aplice.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "phygitalhub.rls.enabled=true")
@Testcontainers(disabledWithoutDocker = true)
class RowLevelSecurityPostgresTest {

    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17")
            .withInitScript("rls-test-init.sql");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "phygitalhub_app");
        registry.add("spring.datasource.password", () -> "app");
    }

    @Autowired
    TenantRepository tenants;
    @Autowired
    LocationRepository locations;
    @Autowired
    DataSource dataSource;

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    @Test
    void rawSqlCannotCrossTenants() {
        Tenant a = tenants.save(new Tenant("rls-a", "A", SubscriptionPlan.STARTER, new TenantBranding("A", null, null, null), Set.of()));
        Tenant b = tenants.save(new Tenant("rls-b", "B", SubscriptionPlan.STARTER, new TenantBranding("B", null, null, null), Set.of()));

        TenantContext.set(a.getId());
        locations.save(new Location("Locația lui A", null));
        TenantContext.set(b.getId());
        locations.save(new Location("Locația lui B", null));

        JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        // SQL nativ, fără niciun filtru: vede doar firma curentă
        TenantContext.set(a.getId());
        assertThat(jdbc.queryForList("SELECT name FROM locations", String.class)).containsExactly("Locația lui A");

        // fără tenant: nimic
        TenantContext.clear();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM locations", Integer.class)).isZero();

        // nu poate scrie în altă firmă
        TenantContext.set(a.getId());
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO locations (id, tenant_id, name, created_at) VALUES (?, ?, 'intrus', now())",
                UUID.randomUUID(), b.getId()))
                .rootCause().hasMessageContaining("row-level security");
    }
}
