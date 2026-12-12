package ro.rorosoftware.phygitalhub;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TenantIsolationTest {

    private static final String KEY = "test-platform-key";

    @Autowired
    MockMvc mvc;

    @BeforeAll
    void createTenants() throws Exception {
        createTenant("{\"slug\":\"la-barlog\",\"name\":\"La Bârlog\",\"plan\":\"PRO\","
                + "\"branding\":{\"primaryColor\":\"#7a3e1d\"},\"modules\":[\"LOYALTY\",\"SMART_TABLES\"]}");
        createTenant("{\"slug\":\"escape-x\",\"name\":\"Escape X\",\"plan\":\"STARTER\"}");

        mvc.perform(post("/api/locations").header("X-Tenant", "la-barlog")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Bârlog Centru\",\"address\":\"Str. Exemplu 1\"}"))
                .andExpect(status().isCreated());
    }

    private void createTenant(String json) throws Exception {
        mvc.perform(post("/api/platform/tenants").header("X-Platform-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
    }

    @Test
    void tenantSeesOnlyItsOwnLocations() throws Exception {
        mvc.perform(get("/api/locations").header("X-Tenant", "la-barlog"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Bârlog Centru"));

        mvc.perform(get("/api/locations").header("X-Tenant", "escape-x"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void tenantIsResolvedFromSubdomain() throws Exception {
        mvc.perform(get("/api/tenant/config").with(r -> {
                    r.setServerName("la-barlog.phygitalhub.test");
                    return r;
                }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("la-barlog"))
                .andExpect(jsonPath("$.branding.appName").value("La Bârlog"))
                .andExpect(jsonPath("$.branding.primaryColor").value("#7a3e1d"))
                .andExpect(jsonPath("$.modules", hasSize(2)));
    }

    @Test
    void requestWithoutTenantIsRejected() throws Exception {
        mvc.perform(get("/api/locations")).andExpect(status().isBadRequest());
    }

    @Test
    void unknownTenantIsNotFound() throws Exception {
        mvc.perform(get("/api/locations").header("X-Tenant", "nu-exista")).andExpect(status().isNotFound());
    }

    @Test
    void platformEndpointsNeedTheKey() throws Exception {
        mvc.perform(get("/api/platform/tenants")).andExpect(status().isForbidden());
        mvc.perform(get("/api/platform/tenants").header("X-Platform-Key", "gresit")).andExpect(status().isForbidden());
        mvc.perform(get("/api/platform/tenants").header("X-Platform-Key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void duplicateSlugIsConflict() throws Exception {
        mvc.perform(post("/api/platform/tenants").header("X-Platform-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slug\":\"escape-x\",\"name\":\"Alt nume\",\"plan\":\"PRO\"}"))
                .andExpect(status().isConflict());
    }
}
