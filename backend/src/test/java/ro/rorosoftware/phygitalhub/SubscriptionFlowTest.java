package ro.rorosoftware.phygitalhub;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

/** Planuri, limite, cereri de upgrade aprobate în hub, echipă, suspendare. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SubscriptionFlowTest {

    @Autowired
    MockMvc mvc;

    private String login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder b, String token, String tenant) {
        b = b.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
        return tenant == null ? b : b.header("X-Tenant", tenant);
    }

    private String body(MockHttpServletRequestBuilder b) throws Exception {
        return mvc.perform(b).andReturn().getResponse().getContentAsString();
    }

    @Test
    void starterFirmUpgradesToProAfterApproval() throws Exception {
        String admin = login("admin@phygitalhub.test", "admin-password-123");
        String created = body(as(post("/api/platform/tenants"), admin, null)
                .content("{\"slug\":\"mic-bistro\",\"name\":\"Mic Bistro\",\"plan\":\"STARTER\",\"modules\":[\"LOYALTY\"],"
                        + "\"owner\":{\"email\":\"owner@bistro.test\",\"password\":\"parola-bistro\"}}"));
        String tenantId = JsonPath.read(created, "$.id");
        String owner = login("owner@bistro.test", "parola-bistro");

        mvc.perform(as(get("/api/tenant/settings"), owner, "mic-bistro"))
                .andExpect(jsonPath("$.plan.plan").value("STARTER"))
                .andExpect(jsonPath("$.usage.maxLocations").value(1));

        // module din plan: da; în afara planului: nu
        mvc.perform(as(put("/api/tenant/modules"), owner, "mic-bistro").content("{\"modules\":[\"LOYALTY\",\"GAMIFICATION\"]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.modules", hasSize(2)));
        mvc.perform(as(put("/api/tenant/modules"), owner, "mic-bistro").content("{\"modules\":[\"LOYALTY\",\"MENU_ORDERS\"]}"))
                .andExpect(status().isForbidden());

        // limita de locații
        mvc.perform(as(post("/api/locations"), owner, "mic-bistro").content("{\"name\":\"Centru\"}")).andExpect(status().isCreated());
        mvc.perform(as(post("/api/locations"), owner, "mic-bistro").content("{\"name\":\"Mall\"}")).andExpect(status().isForbidden());

        // aspect
        mvc.perform(as(patch("/api/tenant/appearance"), owner, "mic-bistro")
                        .content("{\"appName\":\"Bistro Club\",\"primaryColor\":\"#112233\",\"secondaryColor\":\"#ffaa00\",\"coinsPerRon\":2}"))
                .andExpect(jsonPath("$.appName").value("Bistro Club"))
                .andExpect(jsonPath("$.coinsPerRon").value(2));
        mvc.perform(get("/api/tenant/config").header("X-Tenant", "mic-bistro"))
                .andExpect(jsonPath("$.branding.appName").value("Bistro Club"))
                .andExpect(jsonPath("$.active").value(true));

        // cerere de upgrade, apoi a doua cerere e refuzată cât timp prima așteaptă
        String req = body(as(post("/api/tenant/plan-requests"), owner, "mic-bistro")
                .content("{\"plan\":\"PRO\",\"modules\":[\"LOYALTY\",\"GAMIFICATION\",\"MENU_ORDERS\"],\"note\":\"Deschidem a doua locație\"}"));
        String reqId = JsonPath.read(req, "$.id");
        mvc.perform(as(post("/api/tenant/plan-requests"), owner, "mic-bistro").content("{\"plan\":\"ENTERPRISE\"}"))
                .andExpect(status().isConflict());
        mvc.perform(as(get("/api/tenant/settings"), owner, "mic-bistro"))
                .andExpect(jsonPath("$.pendingRequest.requestedPlan").value("PRO"));

        // patronul nu poate aproba singur
        mvc.perform(as(post("/api/platform/plan-requests/" + reqId + "/approve"), owner, null)).andExpect(status().isForbidden());

        // hub-ul vede cererea și firma, cu cifrele ei
        mvc.perform(as(get("/api/platform/plan-requests"), admin, null))
                .andExpect(jsonPath("$[*].tenantSlug", hasItem("mic-bistro")));
        String overview = body(as(get("/api/platform/tenants/overview"), admin, null));
        java.util.List<Object> locs = JsonPath.read(overview, "$[?(@.slug=='mic-bistro')].locations");
        java.util.List<Object> pend = JsonPath.read(overview, "$[?(@.slug=='mic-bistro')].pendingRequest");
        org.assertj.core.api.Assertions.assertThat(locs).containsExactly(1);
        org.assertj.core.api.Assertions.assertThat(pend).containsExactly(true);

        mvc.perform(as(post("/api/platform/plan-requests/" + reqId + "/approve"), admin, null).content("{\"note\":\"Factura trimisă\"}"))
                .andExpect(jsonPath("$.status").value("APPROVED"));
        mvc.perform(as(post("/api/platform/plan-requests/" + reqId + "/approve"), admin, null)).andExpect(status().isConflict());

        mvc.perform(get("/api/tenant/config").header("X-Tenant", "mic-bistro"))
                .andExpect(jsonPath("$.modules", hasSize(3)));
        mvc.perform(as(get("/api/tenant/settings"), owner, "mic-bistro"))
                .andExpect(jsonPath("$.plan.plan").value("PRO"))
                .andExpect(jsonPath("$.pendingRequest").doesNotExist());
        mvc.perform(as(post("/api/locations"), owner, "mic-bistro").content("{\"name\":\"Mall\"}")).andExpect(status().isCreated());

        // adminul suspendă firma: modulele se opresc și nu se mai pot face conturi
        mvc.perform(as(patch("/api/platform/tenants/" + tenantId), admin, null).content("{\"status\":\"SUSPENDED\"}"))
                .andExpect(jsonPath("$.status").value("SUSPENDED"));
        mvc.perform(get("/api/tenant/config").header("X-Tenant", "mic-bistro"))
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.modules", hasSize(0)));
        mvc.perform(post("/api/register").header("X-Tenant", "mic-bistro").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nou@bistro.test\",\"password\":\"parola-noua\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(as(get("/api/loyalty/admin/rewards"), owner, "mic-bistro")).andExpect(status().isForbidden());
    }

    @Test
    void ownerManagesStaffWithinPlanLimits() throws Exception {
        String admin = login("admin@phygitalhub.test", "admin-password-123");
        mvc.perform(as(post("/api/platform/tenants"), admin, null)
                .content("{\"slug\":\"echipa\",\"name\":\"Echipa\",\"plan\":\"STARTER\",\"modules\":[\"LOYALTY\"],"
                        + "\"owner\":{\"email\":\"owner@echipa.test\",\"password\":\"parola-echipa\"}}")).andExpect(status().isCreated());
        String owner = login("owner@echipa.test", "parola-echipa");

        for (int i = 1; i <= 3; i++) {
            mvc.perform(as(post("/api/tenant/staff"), owner, "echipa")
                            .content("{\"email\":\"casier" + i + "@echipa.test\",\"password\":\"parola-casier\",\"displayName\":\"Casier " + i + "\"}"))
                    .andExpect(status().isCreated());
        }
        mvc.perform(as(post("/api/tenant/staff"), owner, "echipa")
                        .content("{\"email\":\"casier4@echipa.test\",\"password\":\"parola-casier\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(as(get("/api/tenant/staff"), owner, "echipa")).andExpect(jsonPath("$", hasSize(4)));

        // casierul lucrează la casă și vede cifrele, dar nu setările
        String casier = login("casier1@echipa.test", "parola-casier");
        mvc.perform(as(get("/api/tenant/stats"), casier, "echipa")).andExpect(status().isOk()).andExpect(jsonPath("$.last14Days", hasSize(14)));
        mvc.perform(as(get("/api/tenant/settings"), casier, "echipa")).andExpect(status().isForbidden());
        mvc.perform(as(post("/api/tenant/staff"), casier, "echipa").content("{\"email\":\"x@echipa.test\",\"password\":\"parola-xxxx\"}"))
                .andExpect(status().isForbidden());

        // scos din echipă: nu mai are acces
        String casierId = JsonPath.read(body(as(get("/api/me"), casier, "echipa")), "$.user.id");
        mvc.perform(as(delete("/api/tenant/staff/" + casierId), owner, "echipa")).andExpect(status().isNoContent());
        mvc.perform(as(get("/api/tenant/stats"), casier, "echipa")).andExpect(status().isForbidden());
        // ultimul patron nu se poate scoate singur
        String ownerId = JsonPath.read(body(as(get("/api/me"), owner, "echipa")), "$.user.id");
        mvc.perform(as(delete("/api/tenant/staff/" + ownerId), owner, "echipa")).andExpect(status().isBadRequest());
    }

    @Test
    void statsCountReceiptsThisMonth() throws Exception {
        String admin = login("admin@phygitalhub.test", "admin-password-123");
        mvc.perform(as(post("/api/platform/tenants"), admin, null)
                .content("{\"slug\":\"cifre\",\"name\":\"Cifre\",\"plan\":\"STARTER\",\"modules\":[\"LOYALTY\",\"GAMIFICATION\"],"
                        + "\"owner\":{\"email\":\"owner@cifre.test\",\"password\":\"parola-cifre\"}}")).andExpect(status().isCreated());
        String owner = login("owner@cifre.test", "parola-cifre");
        String reg = body(post("/api/register").header("X-Tenant", "cifre").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"c@cifre.test\",\"password\":\"parola-client\"}"));
        String client = JsonPath.read(reg, "$.token");
        String code = JsonPath.read(body(as(get("/api/app/me"), client, "cifre")), "$.memberCode");
        mvc.perform(as(post("/api/staff/members/" + code + "/receipt"), owner, "cifre").content("{\"ron\":40}"));
        mvc.perform(as(post("/api/staff/members/" + code + "/receipt"), owner, "cifre").content("{\"ron\":25}"));
        mvc.perform(as(get("/api/tenant/stats"), owner, "cifre"))
                .andExpect(jsonPath("$.customers").value(1))
                .andExpect(jsonPath("$.newCustomersThisMonth").value(1))
                .andExpect(jsonPath("$.visitsThisMonth").value(2))
                .andExpect(jsonPath("$.ronThisMonth").value(65))
                .andExpect(jsonPath("$.coinsIssuedThisMonth").value(65))
                .andExpect(jsonPath("$.last14Days[13].visits").value(2));
    }
}
