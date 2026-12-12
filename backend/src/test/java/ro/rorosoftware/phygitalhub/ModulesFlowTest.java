package ro.rorosoftware.phygitalhub;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

/** Fluxul complet al modulelor de loialitate și gamificare, ca într-o zi la casă. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ModulesFlowTest {

    @Autowired
    MockMvc mvc;

    String owner;
    String plainOwner;

    @BeforeAll
    void setUp() throws Exception {
        String admin = login("admin@phygitalhub.test", "admin-password-123");
        mvc.perform(post("/api/platform/tenants").header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slug\":\"cafe-joc\",\"name\":\"Cafe Joc\",\"plan\":\"PRO\","
                                + "\"modules\":[\"LOYALTY\",\"GAMIFICATION\"],"
                                + "\"owner\":{\"email\":\"owner@cafejoc.test\",\"password\":\"parola-cafe\"}}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/platform/tenants").header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slug\":\"fara-module\",\"name\":\"Fără module\",\"plan\":\"STARTER\","
                                + "\"modules\":[],\"owner\":{\"email\":\"owner@fara.test\",\"password\":\"parola-fara\"}}"))
                .andExpect(status().isCreated());
        owner = login("owner@cafejoc.test", "parola-cafe");
        plainOwner = login("owner@fara.test", "parola-fara");
    }

    private String login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder b, String token, String tenant) {
        return b.header("Authorization", "Bearer " + token).header("X-Tenant", tenant)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private String body(MockHttpServletRequestBuilder b) throws Exception {
        return mvc.perform(b).andReturn().getResponse().getContentAsString();
    }

    @Test
    void fullDayAtTheCounter() throws Exception {
        // administratorul firmei definește un quest și un premiu
        String quest = body(as(post("/api/gamification/admin/quests"), owner, "cafe-joc")
                .content("{\"title\":\"Explorator\",\"description\":\"Joacă 2 jocuri noi\",\"target\":2,\"xpReward\":100,\"coinReward\":50}"));
        String questId = JsonPath.read(quest, "$.id");
        String reward = body(as(post("/api/loyalty/admin/rewards"), owner, "cafe-joc")
                .content("{\"name\":\"Cafea gratuită\",\"cost\":60}"));
        String rewardId = JsonPath.read(reward, "$.id");

        // clientul își face cont din aplicație
        String reg = body(post("/api/register").header("X-Tenant", "cafe-joc").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"ana@client.test\",\"password\":\"parola-ana\",\"displayName\":\"Ana\"}"));
        String ana = JsonPath.read(reg, "$.token");
        String me = body(as(get("/api/app/me"), ana, "cafe-joc"));
        String code = JsonPath.read(me, "$.memberCode");

        // la casă: bon de 30 lei -> 30 monede și 30 XP
        mvc.perform(as(post("/api/staff/members/" + code + "/receipt"), owner, "cafe-joc").content("{\"ron\":30}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coinsAwarded").value(30))
                .andExpect(jsonPath("$.xpAwarded").value(30))
                .andExpect(jsonPath("$.member.coins").value(30));

        // două pași la quest -> terminat: +100 XP, +50 monede
        mvc.perform(as(post("/api/staff/members/" + code.toLowerCase() + "/quests/" + questId + "/progress"), owner, "cafe-joc"))
                .andExpect(jsonPath("$.justCompleted").value(false));
        mvc.perform(as(post("/api/staff/members/" + code + "/quests/" + questId + "/progress"), owner, "cafe-joc"))
                .andExpect(jsonPath("$.justCompleted").value(true));
        mvc.perform(as(post("/api/staff/members/" + code + "/quests/" + questId + "/progress"), owner, "cafe-joc"))
                .andExpect(status().isConflict());

        mvc.perform(as(get("/api/app/me"), ana, "cafe-joc"))
                .andExpect(jsonPath("$.coins").value(80))
                .andExpect(jsonPath("$.level.xp").value(130))
                .andExpect(jsonPath("$.level.level").value(2));
        mvc.perform(as(get("/api/gamification/quests"), ana, "cafe-joc"))
                .andExpect(jsonPath("$[0].completed").value(true))
                .andExpect(jsonPath("$[0].progress").value(2));

        // clientul ia premiul: 80 - 60 = 20; al doilea nu mai ajunge
        String red = body(as(post("/api/loyalty/rewards/" + rewardId + "/redeem"), ana, "cafe-joc"));
        String redCode = JsonPath.read(red, "$.code");
        mvc.perform(as(post("/api/loyalty/rewards/" + rewardId + "/redeem"), ana, "cafe-joc"))
                .andExpect(status().isConflict());
        mvc.perform(as(get("/api/app/me"), ana, "cafe-joc")).andExpect(jsonPath("$.coins").value(20));

        // la casă se validează codul o singură dată
        mvc.perform(as(post("/api/staff/redemptions/" + redCode + "/use"), owner, "cafe-joc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.redemption.status").value("USED"))
                .andExpect(jsonPath("$.redemption.rewardName").value("Cafea gratuită"))
                .andExpect(jsonPath("$.customer").value("Ana"));
        mvc.perform(as(post("/api/staff/redemptions/" + redCode + "/use"), owner, "cafe-joc"))
                .andExpect(status().isConflict());

        // clasamentul lunii
        mvc.perform(as(get("/api/gamification/leaderboard"), ana, "cafe-joc"))
                .andExpect(jsonPath("$.top", hasSize(1)))
                .andExpect(jsonPath("$.me.xp").value(130))
                .andExpect(jsonPath("$.me.rank").value(1));

        // clientul nu are acces la casă
        mvc.perform(as(post("/api/staff/members/" + code + "/receipt"), ana, "cafe-joc").content("{\"ron\":1000}"))
                .andExpect(status().isForbidden());

        // un premiu dezactivat nu mai apare
        mvc.perform(as(patch("/api/loyalty/admin/rewards/" + rewardId), owner, "cafe-joc").content("{\"active\":false}"))
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(as(get("/api/loyalty/rewards"), ana, "cafe-joc")).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void modulesNotEnabledAreBlockedOnTheServer() throws Exception {
        mvc.perform(as(get("/api/loyalty/admin/rewards"), plainOwner, "fara-module")).andExpect(status().isForbidden());
        mvc.perform(as(get("/api/gamification/admin/quests"), plainOwner, "fara-module")).andExpect(status().isForbidden());
        // dar locațiile (nucleul) merg
        mvc.perform(as(get("/api/locations"), plainOwner, "fara-module")).andExpect(status().isOk());
    }

    @Test
    void existingAccountCanJoinAnotherFirm() throws Exception {
        // patronul firmei fără module are deja cont; intră ca client la Cafe Joc
        mvc.perform(as(get("/api/app/me"), plainOwner, "cafe-joc")).andExpect(status().isForbidden());
        mvc.perform(as(post("/api/app/join"), plainOwner, "cafe-joc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.coins").value(0));
        mvc.perform(as(get("/api/loyalty/admin/rewards"), plainOwner, "cafe-joc")).andExpect(status().isForbidden());
    }

    @Test
    void unknownMemberCodeIsNotFound() throws Exception {
        mvc.perform(as(get("/api/staff/members/NUEXISTA"), owner, "cafe-joc")).andExpect(status().isNotFound());
    }
}
