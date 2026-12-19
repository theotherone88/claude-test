package com.example.springapp.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** GET /api/markets and /api/markets/{symbol}, against the sample data loaded at startup. */
@SpringBootTest(properties = {"bankapp.demo-data.enabled=false", "bankapp.markets.sample-data=true"})
@Transactional
class MarketApiTests {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired WebApplicationContext context;
    MockMvc mvc;
    MockHttpSession alice;

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Alice","lastName":"Smith","email":"alice@example.com","password":"%s"}"""
                                .formatted(PASSWORD)))
                .andExpect(status().isCreated());
        MvcResult login = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"alice@example.com","password":"%s"}""".formatted(PASSWORD)))
                .andExpect(status().isOk()).andReturn();
        alice = (MockHttpSession) login.getRequest().getSession(false);
    }

    @Test
    void overviewListsTheMajorIndicesByRegion() throws Exception {
        String body = mvc.perform(get("/api/markets").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(10)))
                .andExpect(jsonPath("$[0].symbol").value("SPX"))
                .andExpect(jsonPath("$[0].region").value("AMERICAS"))
                .andExpect(jsonPath("$[0].timeZone").value("America/New_York"))
                .andExpect(jsonPath("$[0].opensAt").value("09:30"))
                .andExpect(jsonPath("$[3].symbol").value("DAX"))
                .andExpect(jsonPath("$[3].region").value("EUROPE"))
                .andExpect(jsonPath("$[9].region").value("ASIA_PACIFIC"))
                .andExpect(jsonPath("$[0].recent", hasSize(30)))
                .andReturn().getResponse().getContentAsString();

        List<Map<String, Object>> all = JsonPath.read(body, "$");
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        for (Map<String, Object> m : all) {
            BigDecimal value = new BigDecimal(m.get("value").toString());
            BigDecimal previous = new BigDecimal(m.get("previousClose").toString());
            BigDecimal change = new BigDecimal(m.get("change").toString());
            assertThat(value.subtract(previous)).as("%s change", m.get("symbol")).isEqualByComparingTo(change);
            assertThat(new BigDecimal(m.get("high52Weeks").toString())).isGreaterThanOrEqualTo(value);
            assertThat(new BigDecimal(m.get("low52Weeks").toString())).isLessThanOrEqualTo(value);

            LocalDate asOf = LocalDate.parse(m.get("asOf").toString());
            assertThat(asOf).isBefore(today);
            assertThat(asOf.getDayOfWeek()).isNotIn(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY);
            // the trend line ends with the latest close
            List<?> recent = (List<?>) m.get("recent");
            assertThat(new BigDecimal(recent.getLast().toString())).isEqualByComparingTo(value);
        }
    }

    @Test
    void historyCoversTheAskedRangeOldestFirst() throws Exception {
        String month = mvc.perform(get("/api/markets/dax").param("range", "1M").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.symbol").value("DAX"))   // symbols are case-insensitive
                .andExpect(jsonPath("$.range").value("1M"))
                .andReturn().getResponse().getContentAsString();
        List<String> dates = JsonPath.read(month, "$.points[*].date");
        assertThat(dates).hasSizeBetween(20, 24).isSorted();
        LocalDate first = LocalDate.parse(dates.getFirst());
        LocalDate last = LocalDate.parse(dates.getLast());
        assertThat(first).isAfterOrEqualTo(last.minusMonths(1));

        List<Object> closes = JsonPath.read(month, "$.points[*].close");
        BigDecimal change = new BigDecimal(JsonPath.read(month, "$.change").toString());
        assertThat(new BigDecimal(closes.getLast().toString()).subtract(new BigDecimal(closes.getFirst().toString())))
                .isEqualByComparingTo(change);

        String year = mvc.perform(get("/api/markets/DAX").param("range", "1Y").session(alice))
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<List<?>>read(year, "$.points").size()).isGreaterThan(250);

        // the default is three months
        mvc.perform(get("/api/markets/DAX").session(alice)).andExpect(jsonPath("$.range").value("3M"));
    }

    @Test
    void unknownIndexBadRangeAndLoggedOut() throws Exception {
        mvc.perform(get("/api/markets/NOPE").session(alice)).andExpect(status().isNotFound());
        mvc.perform(get("/api/markets/DAX").param("range", "5Y").session(alice))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.range").value("must be one of 1M, 3M, 6M, 1Y"));
        mvc.perform(get("/api/markets")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/markets/DAX")).andExpect(status().isUnauthorized());
    }
}
