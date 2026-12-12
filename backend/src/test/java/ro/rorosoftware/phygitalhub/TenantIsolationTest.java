package ro.rorosoftware.phygitalhub;

import static org.hamcrest.Matchers.hasItems;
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

import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TenantIsolationTest {

    @Autowired
    MockMvc mvc;

    String admin;
    String barlogOwner;
    String escapeOwner;

    @BeforeAll
    void setUp() throws Exception {
        admin = login("admin@phygitalhub.test", "admin-password-123");

        createTenant("{\"slug\":\"la-barlog\",\"name\":\"La Bârlog\",\"plan\":\"PRO\","
                + "\"branding\":{\"primaryColor\":\"#7a3e1d\"},\"modules\":[\"LOYALTY\",\"SMART_TABLES\"],"
                + "\"owner\":{\"email\":\"owner@barlog.test\",\"password\":\"parola-barlog\"}}");
        createTenant("{\"slug\":\"escape-x\",\"name\":\"Escape X\",\"plan\":\"STARTER\","
                + "\"owner\":{\"email\":\"owner@escape.test\",\"password\":\"parola-escape\"}}");

        barlogOwner = login("owner@barlog.test", "parola-barlog");
        escapeOwner = login("owner@escape.test", "parola-escape");

        mvc.perform(post("/api/locations").header("X-Tenant", "la-barlog").header("Authorization", bearer(barlogOwner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Bârlog Centru\",\"address\":\"Str. Exemplu 1\"}"))
                .andExpect(status().isCreated());
    }

    private void createTenant(String json) throws Exception {
        mvc.perform(post("/api/platform/tenants").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
    }

    private String login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    void ownerSeesOnlyOwnTenantLocations() throws Exception {
        mvc.perform(get("/api/locations").header("X-Tenant", "la-barlog").header("Authorization", bearer(barlogOwner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Bârlog Centru"));

        mvc.perform(get("/api/locations").header("X-Tenant", "escape-x").header("Authorization", bearer(escapeOwner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void ownerOfOneTenantHasNoAccessToAnother() throws Exception {
        mvc.perform(get("/api/locations").header("X-Tenant", "la-barlog").header("Authorization", bearer(escapeOwner)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/me").header("X-Tenant", "la-barlog").header("Authorization", bearer(escapeOwner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").doesNotExist());
    }

    @Test
    void meShowsRoleInCurrentTenant() throws Exception {
        mvc.perform(get("/api/me").header("X-Tenant", "la-barlog").header("Authorization", bearer(barlogOwner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value("owner@barlog.test"))
                .andExpect(jsonPath("$.role").value("OWNER"));
    }

    @Test
    void customerCanRegisterAndReadButNotCreateLocations() throws Exception {
        String body = mvc.perform(post("/api/register").header("X-Tenant", "la-barlog")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"Client@Mail.test\",\"password\":\"parola-client\",\"displayName\":\"Ana\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String customer = JsonPath.read(body, "$.token");

        mvc.perform(get("/api/me").header("X-Tenant", "la-barlog").header("Authorization", bearer(customer)))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.user.email").value("client@mail.test"));
        mvc.perform(get("/api/locations").header("X-Tenant", "la-barlog").header("Authorization", bearer(customer)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/locations").header("X-Tenant", "la-barlog").header("Authorization", bearer(customer))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Nu am voie\"}"))
                .andExpect(status().isForbidden());
        // clientul unei firme nu e membru în alta
        mvc.perform(get("/api/locations").header("X-Tenant", "escape-x").header("Authorization", bearer(customer)))
                .andExpect(status().isForbidden());
    }

    @Test
    void tenantIsResolvedFromSubdomainAndConfigIsPublic() throws Exception {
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
    void requestsWithoutTokenOrTenantAreRejected() throws Exception {
        mvc.perform(get("/api/locations").header("X-Tenant", "la-barlog")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/locations").header("Authorization", bearer(barlogOwner))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/locations").header("X-Tenant", "nu-exista")).andExpect(status().isNotFound());
        mvc.perform(get("/api/locations").header("X-Tenant", "la-barlog").header("Authorization", "Bearer token.fals.x"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"owner@barlog.test\",\"password\":\"gresit\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nimeni@x.test\",\"password\":\"gresit\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void platformEndpointsNeedPlatformAdmin() throws Exception {
        mvc.perform(get("/api/platform/tenants")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/platform/tenants").header("Authorization", bearer(barlogOwner))).andExpect(status().isForbidden());
        mvc.perform(get("/api/platform/tenants").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                // alte clase de test pot crea firme în același context Spring: verificăm doar că ale noastre apar
                .andExpect(jsonPath("$[*].slug", hasItems("la-barlog", "escape-x")));
    }

    @Test
    void platformAdminHasOwnerAccessToAnyTenant() throws Exception {
        mvc.perform(get("/api/me").header("X-Tenant", "escape-x").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.role").value("OWNER"));
    }

    @Test
    void duplicateSlugIsConflict() throws Exception {
        mvc.perform(post("/api/platform/tenants").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slug\":\"escape-x\",\"name\":\"Alt nume\",\"plan\":\"PRO\"}"))
                .andExpect(status().isConflict());
    }
}
