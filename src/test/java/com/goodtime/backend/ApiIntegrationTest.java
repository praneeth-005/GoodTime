package com.goodtime.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.goodtime.backend.repository.*;
import com.goodtime.backend.service.GoogleTokenVerifier;
import jakarta.servlet.http.Cookie;
import java.time.*;
import java.math.BigDecimal;
import java.util.UUID;
import com.goodtime.backend.domain.Tradition;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

@SpringBootTest(properties = {"goodtime.google-client-id=test-google-client", "goodtime.admin-stats-token=test-admin-token"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiIntegrationTest {
    private static final String HEADER = "X-Visitor-Id";
    private static PostgreSQLContainer<?> postgres;

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired PanchangCacheRepository cache;
    @Autowired ContactRepository contacts;
    @MockitoBean GoogleTokenVerifier google;

    @TestConfiguration
    static class FixedTime {
        @Bean @Primary
        Clock fixedClock() { return Clock.fixed(Instant.parse("2026-12-06T14:00:00Z"), ZoneOffset.UTC); }
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        String external = System.getenv("GOODTIME_TEST_DB_URL");
        if (external != null && !external.isBlank()) {
            registry.add("spring.datasource.url", () -> external);
            registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("GOODTIME_TEST_DB_USER", "goodtime"));
            registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("GOODTIME_TEST_DB_PASSWORD", ""));
        } else if (DockerClientFactory.instance().isDockerAvailable()) {
            postgres = new PostgreSQLContainer<>("postgres:16-alpine");
            postgres.start();
            registry.add("spring.datasource.url", postgres::getJdbcUrl);
            registry.add("spring.datasource.username", postgres::getUsername);
            registry.add("spring.datasource.password", postgres::getPassword);
        }
    }

    @AfterAll
    static void stopContainer() {
        if (postgres != null) postgres.stop();
    }

    @Test
    void guestProfilesAreTemporaryAndRequireTheTabToken() throws Exception {
        var first = mvc.perform(get("/api/v1/profiles"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.profiles").isEmpty())
                .andExpect(header().doesNotExist("Set-Cookie")).andReturn().getResponse();
        String token = first.getHeader(HEADER);
        assertThat(token).matches("[a-zA-Z0-9_-]{43}");
        String mine = create(token, "My profile");
        String family = create(token, "Family profile");
        var cookie = new Cookie("gt_visitor_id", token);
        mvc.perform(get("/api/v1/profiles").cookie(cookie)).andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("Max-Age=0")))
                .andExpect(jsonPath("$.profiles").isEmpty());
        mvc.perform(get("/api/v1/profiles").header(HEADER, token)).andExpect(status().isOk())
                .andExpect(header().string(HEADER, token)).andExpect(jsonPath("$.activeProfileId").value(mine))
                .andExpect(jsonPath("$.profiles.length()").value(2));
        assertThat(jdbc.queryForObject("select count(*) from user_profiles where id = ?", Long.class, UUID.fromString(mine))).isZero();

        mvc.perform(put("/api/v1/profiles/" + family).header(HEADER, token).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"profileName":"Updated","languageCode":"te","birthNakshatra":"Rohini","rahuRule":"NOT_USED",
                         "location":{"lat":13.08,"lng":80.27,"tz":"Asia/Kolkata","tradition":"Tamil"}}
                        """)).andExpect(status().isOk()).andExpect(jsonPath("$.profileName").value("Updated"))
                .andExpect(jsonPath("$.birthNakshatra").value("ROHINI")).andExpect(jsonPath("$.tradition").value("TAMIL"));
        mvc.perform(post("/api/v1/profiles/" + family + "/activate")).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/muhurat/now").param("profileId", family)).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/profiles/" + family + "/activate").header(HEADER, token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.activeProfileId").value(family));
        mvc.perform(delete("/api/v1/profiles/" + family).header(HEADER, token)).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/profiles").header(HEADER, token)).andExpect(jsonPath("$.activeProfileId").value(mine));
        mvc.perform(delete("/api/v1/profiles/" + mine).header(HEADER, token)).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/profiles").header(HEADER, token)).andExpect(jsonPath("$.profiles").isEmpty());
    }

    @Test
    void cachesAstronomyAndPreviewUsesUnsavedRules() throws Exception {
        long before = cache.count();
        boolean existing = cache.findByPanchangDateAndLatGridAndLngGridAndTimezoneAndTradition(
                LocalDate.parse("2026-12-06"), new BigDecimal("12.98"), new BigDecimal("77.60"),
                "Asia/Kolkata", Tradition.GENERAL).isPresent();
        var response = mvc.perform(get("/api/v1/muhurat/timeline").param("startDate", "2026-12-06").param("days", "1")
                        .param("lat", "12.9811").param("lng", "77.5961").param("tz", "Asia/Kolkata").param("tradition", "GENERAL"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.timeline[0].panchang.sunrise").exists())
                .andExpect(jsonPath("$.timeline[0].slots[0].from").value("2026-12-05T18:30:00Z"))
                .andReturn().getResponse();
        assertThat(cache.count()).isEqualTo(before + (existing ? 0 : 1));
        String preview = mvc.perform(post("/api/v1/muhurat/timeline/preview").header(HEADER, response.getHeader(HEADER))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                        {"startDate":"2026-12-06","days":1,"location":{"lat":12.9790,"lng":77.5969,"tz":"Asia/Kolkata","tradition":"GENERAL"},
                         "rules":{"rahu":"NOT_USED"}}
                        """)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(cache.count()).isEqualTo(before + (existing ? 0 : 1));
        assertThat(response.getContentAsString()).contains("\"primaryFactor\":\"RAHU_KALAM\"");
        assertThat(preview).doesNotContain("\"primaryFactor\":\"RAHU_KALAM\"");
        assertThat(preview).contains("\"primaryFactor\":\"VARJYAM\"");
        if (postgres != null || System.getenv("GOODTIME_TEST_DB_URL") != null) {
            String jsonType = jdbc.queryForObject("select jsonb_typeof(panchang_payload) from panchang_daily_cache where lat_grid=12.98 limit 1", String.class);
            assertThat(jsonType).isEqualTo("object");
        }
        mvc.perform(get("/api/v1/muhurat/timeline").param("startDate", "2026-12-06").param("days", "2").param("page", "2")
                        .param("lat", "16.5730").param("lng", "80.3575").param("tz", "Asia/Kolkata"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.startDate").value("2026-12-08"))
                .andExpect(jsonPath("$.timeline.length()").value(2));
    }

    @Test
    void flywaySeedsLocalizedFestivalsAndNowAndBirthEndpointsWork() throws Exception {
        Integer migrations = jdbc.queryForObject("select count(*) from \"flyway_schema_history\" where \"success\" = true and \"version\" in ('1','2','3','4','5')", Integer.class);
        assertThat(migrations).isEqualTo(5);
        mvc.perform(get("/api/v1/calendar/2026/11").param("lang", "hi")
                        .param("lat", "16.5730").param("lng", "80.3575").param("tz", "Asia/Kolkata"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.days.length()").value(30))
                .andExpect(jsonPath("$.festivals[*].name", org.hamcrest.Matchers.hasItem("दीपावली")));
        mvc.perform(get("/api/v1/muhurat/now")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/muhurat/now").param("lat", "16.5730").param("lng", "80.3575").param("tz", "Asia/Kolkata"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.current.status").exists()).andExpect(jsonPath("$.next.status").exists())
                .andExpect(jsonPath("$.currentTithi.name").isString()).andExpect(jsonPath("$.currentNakshatra.name").isString())
                .andExpect(jsonPath("$.nextTransitionAt").isString()).andExpect(jsonPath("$.remainingMinutes").isNumber());
        mvc.perform(get("/api/v1/muhurat/timeline").param("startDate", "2026-11-08").param("days", "1")
                        .param("lat", "16.5730").param("lng", "80.3575").param("tz", "Asia/Kolkata"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.timeline[0].festivals[*].name", org.hamcrest.Matchers.hasItem("Diwali")));
        mvc.perform(get("/api/v1/panchang/nakshatra-windows").param("dob", "2025-12-06")
                        .param("lat", "16.5730").param("lng", "80.3575").param("tz", "Asia/Kolkata"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.windows[0].rashi").exists());
        mvc.perform(get("/api/v1/meta/languages")).andExpect(jsonPath("$.length()").value(12));
        mvc.perform(get("/api/v1/meta/nakshatras").param("lang", "te")).andExpect(jsonPath("$.length()").value(27));
        mvc.perform(get("/api/v1/meta/traditions")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/meta/color-guide")).andExpect(jsonPath("$.length()").value(3));
        mvc.perform(post("/api/v1/location/resolve").contentType(MediaType.APPLICATION_JSON).content("{\"denied\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.latitude").value(16.573))
                .andExpect(jsonPath("$.fallback").value(true));
        mvc.perform(post("/api/v1/location/resolve")).andExpect(status().isBadRequest());
        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(post("/api/v1/location/resolve").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"latitude\":16.9919,\"longitude\":81.8153,\"timezone\":\"Asia/Calcutta\"}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.locationLabel").value("Hukumpeta, Andhra Pradesh, India"))
                    .andExpect(jsonPath("$.state").value("Andhra Pradesh")).andExpect(jsonPath("$.timezone").value("Asia/Kolkata"))
                    .andExpect(jsonPath("$.tradition").value("TELUGU")).andExpect(jsonPath("$.latitude").value(16.9919));
            mvc.perform(get("/api/v1/location/search").param("q", "Rajahmundry"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$[0].label").value("Rajamahendravaram, Andhra Pradesh, India"))
                    .andExpect(jsonPath("$[0].country").value("India")).andExpect(jsonPath("$[0].timezone").value("Asia/Kolkata"))
                    .andExpect(jsonPath("$[0].longitude").isNumber());
        }
        assertThat(jdbc.queryForObject("select count(*) from location_label_cache where lat_grid=16.992 and lng_grid=81.815", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from location_search_cache where query='rajahmundry'", Integer.class)).isEqualTo(1);
        mvc.perform(get("/api/v1/location/search").param("q", "Visakhapatnam"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].label").value("Visakhapatnam, Andhra Pradesh, India"));
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andExpect(jsonPath("$.paths").exists());
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
    }

    @Test
    void validatesInputAndStoresContactWithoutEchoingIt() throws Exception {
        mvc.perform(get("/api/ready")).andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("goodtime")).andExpect(jsonPath("$.status").value("UP"))
                .andExpect(header().doesNotExist("Set-Cookie"));
        long before = contacts.count();
        mvc.perform(post("/api/v1/contact").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"invalid\",\"message\":\" \"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors").isArray());
        mvc.perform(post("/api/v1/contact").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"review@example.com\",\"message\":\"Test feedback\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").isNumber()).andExpect(jsonPath("$.message").doesNotExist());
        assertThat(contacts.count()).isEqualTo(before + 1);
        mvc.perform(get("/api/v1/muhurat/now").param("tz", "Invalid/Timezone")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/muhurat/timeline").param("days", "200")).andExpect(status().isBadRequest());
        mvc.perform(options("/api/v1/profiles").header("Origin", "http://127.0.0.1:5173")
                        .header("Access-Control-Request-Method", "GET").header("Access-Control-Request-Headers", HEADER))
                .andExpect(header().string("Access-Control-Allow-Origin", "http://127.0.0.1:5173"));
    }

    private String create(String token, String name) throws Exception {
        var response = mvc.perform(post("/api/v1/profiles").header(HEADER, token).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(java.util.Map.of("profileName", name,
                                "location", java.util.Map.of("lat", 16.573, "lng", 80.3575, "tz", "Asia/Kolkata")))))
                .andExpect(status().isCreated()).andReturn().getResponse();
        return json.readTree(response.getContentAsString()).get("id").asText();
    }

    @Test
    void googleSignInMergesGuestProfilesAndKeepsTheAccountActiveProfile() throws Exception {
        String original = guestToken();
        String originalProfile = create(original, "Account profile");
        org.mockito.Mockito.when(google.verifyAccessToken("valid-google-token", "test-google-client"))
                .thenReturn(new GoogleTokenVerifier.VerifiedUser("profile-merge-" + UUID.randomUUID(), "profile-merge@example.com", "Account", null));
        String account = googleSignIn(original);
        assertThat(account).isNotEqualTo(original);
        String guest = guestToken();
        String imported = create(guest, "Guest profile");
        assertThat(googleSignIn(guest)).isEqualTo(account);
        assertThat(googleSignIn(guest)).isEqualTo(account);
        mvc.perform(get("/api/v1/profiles").cookie(new Cookie("gt_visitor_id", account)))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HEADER))
                .andExpect(jsonPath("$.activeProfileId").value(originalProfile))
                .andExpect(jsonPath("$.profiles.length()").value(2))
                .andExpect(jsonPath("$.profiles[*].id", org.hamcrest.Matchers.hasItem(imported)));
        assertThat(jdbc.queryForObject("select count(*) from user_profiles where id = ?", Long.class, UUID.fromString(imported))).isEqualTo(1);
        mvc.perform(get("/api/v1/profiles").header(HEADER, guest))
                .andExpect(status().isOk()).andExpect(jsonPath("$.profiles").isEmpty());
    }

    @Test
    void globalPlacesAndFutureObservancesAreAvailable() throws Exception {
        mvc.perform(get("/api/v1/location/search").param("q", "Toronto"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].label").value("Toronto, Ontario, Canada"))
                .andExpect(jsonPath("$[0].timezone").value("America/Toronto"));
        mvc.perform(post("/api/v1/location/resolve").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"latitude\":43.65348,\"longitude\":-79.38393}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.country").value("Canada"))
                .andExpect(jsonPath("$.timezone").value("America/Toronto"));
        mvc.perform(get("/api/v1/calendar/2028/10").param("lat", "28.61").param("lng", "77.21").param("tz", "Asia/Kolkata"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.festivals[?(@.name == 'Diwali')].date",
                        org.hamcrest.Matchers.hasItem("2028-10-17")))
                .andExpect(jsonPath("$.festivals[*].name", org.hamcrest.Matchers.hasItems("Ekadashi", "Pradosham",
                        "Purnima", "Sankashti Chaturthi", "Amavasya")));
    }

    @Test
    void finderRanksFutureWindowsAndStatsRequireAuthorization() throws Exception {
        String guest = guestToken();
        String profile = create(guest, "Finder profile");
        var response = mvc.perform(get("/api/v1/muhurat/finder").header(HEADER, guest)
                        .param("activity", "TRAVEL").param("days", "7").param("profileId", profile))
                .andExpect(status().isOk()).andExpect(jsonPath("$.windows").isNotEmpty())
                .andReturn().getResponse();
        int last = 100;
        for (var window : json.readTree(response.getContentAsString()).get("windows")) {
            assertThat(Instant.parse(window.get("from").asText())).isAfterOrEqualTo(Instant.parse("2026-12-06T14:00:00Z"));
            assertThat(window.get("score").asInt()).isBetween(0, last);
            last = window.get("score").asInt();
        }
        mvc.perform(get("/api/admin/stats")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/stats").header("Authorization", "Bearer test-admin-token")).andExpect(status().isOk())
                .andExpect(jsonPath("$.googleAccounts").isNumber()).andExpect(jsonPath("$.panchangCache.hitRate").isNumber());
    }

    @Test
    void contactsAreLimitedPerVisitorAndIp() throws Exception {
        String guest = guestToken();
        for (int i = 0; i < 21; i++) {
            var request = post("/api/v1/contact").with(item -> { item.setRemoteAddr("192.0.2.43"); return item; })
                    .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"invalid\",\"message\":\"\"}");
            if (i < 4) request.header(HEADER, guest);
            var result = mvc.perform(request);
            if (i == 3 || i == 20) result.andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));
            else result.andExpect(status().isBadRequest());
        }
    }

    private String guestToken() throws Exception {
        return mvc.perform(get("/api/v1/profiles")).andReturn().getResponse().getHeader(HEADER);
    }

    private String googleSignIn(String token) throws Exception {
        return mvc.perform(post("/api/v1/auth/google").header(HEADER, token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accessToken\":\"valid-google-token\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(header().doesNotExist(HEADER))
                .andReturn().getResponse().getCookie("gt_visitor_id").getValue();
    }
}
