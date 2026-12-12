package ro.rorosoftware.phygitalhub;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

/** Questuri care se completează singure din bonurile de la casă, inclusiv resetarea săptămânală. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(QuestCriteriaTest.ClockOverride.class)
class QuestCriteriaTest {

    @TestConfiguration
    static class ClockOverride {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock();
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    MutableClock clock;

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

    private String createFirm(String slug, String modules, String ownerEmail) throws Exception {
        String admin = login("admin@phygitalhub.test", "admin-password-123");
        mvc.perform(post("/api/platform/tenants").header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"slug\":\"" + slug + "\",\"name\":\"" + slug + "\",\"plan\":\"PRO\",\"modules\":" + modules
                                + ",\"owner\":{\"email\":\"" + ownerEmail + "\",\"password\":\"parola-owner\"}}"))
                .andExpect(status().isCreated());
        return login(ownerEmail, "parola-owner");
    }

    private String quest(String owner, String tenant, String json) throws Exception {
        String body = mvc.perform(as(post("/api/gamification/admin/quests"), owner, tenant).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    @Test
    void receiptsAdvanceAutomaticQuests() throws Exception {
        String owner = createFirm("auto-q", "[\"LOYALTY\",\"GAMIFICATION\"]", "owner@autoq.test");
        String visits = quest(owner, "auto-q", "{\"title\":\"3 vizite pe săptămână\",\"target\":3,\"xpReward\":30,\"coinReward\":0,"
                + "\"criterion\":\"VISITS\",\"period\":\"WEEKLY\"}");
        quest(owner, "auto-q", "{\"title\":\"Cheltuie 100 lei\",\"target\":100,\"xpReward\":0,\"coinReward\":20,\"criterion\":\"SPEND_RON\"}");
        quest(owner, "auto-q", "{\"title\":\"Un bon de 80 lei\",\"target\":1,\"xpReward\":15,\"coinReward\":0,"
                + "\"criterion\":\"RECEIPT_MIN_RON\",\"minRon\":80}");

        String reg = mvc.perform(post("/api/register").header("X-Tenant", "auto-q").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"bob@autoq.test\",\"password\":\"parola-bob\",\"displayName\":\"Bob\"}"))
                .andReturn().getResponse().getContentAsString();
        String bob = JsonPath.read(reg, "$.token");
        String code = JsonPath.read(mvc.perform(as(get("/api/app/me"), bob, "auto-q")).andReturn().getResponse().getContentAsString(),
                "$.memberCode");

        // 50 lei: nimic terminat; 90 lei: „Cheltuie 100” și „Un bon de 80” se termină
        mvc.perform(as(post("/api/staff/members/" + code + "/receipt"), owner, "auto-q").content("{\"ron\":50}"))
                .andExpect(jsonPath("$.completedQuests", hasSize(0)));
        mvc.perform(as(post("/api/staff/members/" + code + "/receipt"), owner, "auto-q").content("{\"ron\":90}"))
                .andExpect(jsonPath("$.completedQuests", hasSize(2)))
                // 140 monede din bonuri + 20 din quest; XP: 140 din bonuri + 15
                .andExpect(jsonPath("$.member.coins").value(160))
                .andExpect(jsonPath("$.member.level.xp").value(155));

        mvc.perform(as(get("/api/gamification/quests"), bob, "auto-q"))
                .andExpect(jsonPath("$[0].progress").value(2))
                .andExpect(jsonPath("$[0].period").value("WEEKLY"))
                .andExpect(jsonPath("$[1].progress").value(100))
                .andExpect(jsonPath("$[1].completed").value(true))
                .andExpect(jsonPath("$[2].completed").value(true));

        // questurile automate nu se avansează din buton
        mvc.perform(as(post("/api/staff/members/" + code + "/quests/" + visits + "/progress"), owner, "auto-q"))
                .andExpect(status().isConflict());

        // a treia vizită în aceeași săptămână termină questul săptămânal
        mvc.perform(as(post("/api/staff/members/" + code + "/receipt"), owner, "auto-q").content("{\"ron\":10}"))
                .andExpect(jsonPath("$.completedQuests", hasSize(1)))
                .andExpect(jsonPath("$.completedQuests[0].title").value("3 vizite pe săptămână"));

        // săptămâna viitoare questul săptămânal pornește de la zero; cele „o dată” rămân terminate
        clock.advance(Duration.ofDays(7));
        mvc.perform(as(get("/api/gamification/quests"), bob, "auto-q"))
                .andExpect(jsonPath("$[0].progress").value(0))
                .andExpect(jsonPath("$[0].completed").value(false))
                .andExpect(jsonPath("$[1].completed").value(true));
        mvc.perform(as(post("/api/staff/members/" + code + "/receipt"), owner, "auto-q").content("{\"ron\":10}"))
                .andExpect(jsonPath("$.completedQuests", hasSize(0)));
        mvc.perform(as(get("/api/gamification/quests"), bob, "auto-q")).andExpect(jsonPath("$[0].progress").value(1));
    }

    @Test
    void automaticQuestsNeedLoyaltyAndAThreshold() throws Exception {
        String owner = createFirm("doar-gam", "[\"GAMIFICATION\"]", "owner@doargam.test");
        mvc.perform(as(post("/api/gamification/admin/quests"), owner, "doar-gam")
                        .content("{\"title\":\"x\",\"target\":2,\"xpReward\":1,\"coinReward\":0,\"criterion\":\"VISITS\"}"))
                .andExpect(status().isBadRequest());
        String both = createFirm("prag", "[\"LOYALTY\",\"GAMIFICATION\"]", "owner@prag.test");
        mvc.perform(as(post("/api/gamification/admin/quests"), both, "prag")
                        .content("{\"title\":\"x\",\"target\":1,\"xpReward\":1,\"coinReward\":0,\"criterion\":\"RECEIPT_MIN_RON\"}"))
                .andExpect(status().isBadRequest());
    }
}
