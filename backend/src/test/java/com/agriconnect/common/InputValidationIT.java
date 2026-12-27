package com.agriconnect.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Bad input must be refused with a message that tells the user what to fix. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InputValidationIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbc;

    private String seller;
    private long farm;

    @BeforeEach
    void setUp() throws Exception {
        seller = token(register(unique("Org"), unique("s") + "@test.com", "password1", "OWNER"));
        farm = id(send(post("/api/farms"), seller, Map.of("name", "F", "location", "Lagos", "sizeHectares", 2.25)));
    }

    @Test
    void email_ignoresCase_atSignUpAndLogin() throws Exception {
        String email = unique("Mixed") + "@Test.com";
        register(unique("Org"), email, "password1", "OWNER").andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email.toLowerCase()));

        register(unique("Org"), email.toUpperCase(), "password1", "OWNER").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Email already registered"));
        login(email.toUpperCase()).andExpect(status().isOk());
    }

    @Test
    void emailMigration_lowercases_butLeavesAccountsDifferingOnlyByCaseUsable() throws Exception {
        String single = unique("Single") + "@Test.com";
        String twin = unique("Twin") + "@Test.com";
        String other = unique("other") + "@test.com";
        register(unique("Org"), single, "password1", "OWNER");
        register(unique("Org"), twin, "password1", "OWNER");
        register(unique("Org"), other, "password1", "OWNER");
        // Recreate what the old, case-sensitive sign-up could store.
        jdbc.update("UPDATE users SET email = ? WHERE email = ?", single, single.toLowerCase());
        jdbc.update("UPDATE users SET email = ? WHERE email = ?", twin, other);

        jdbc.execute(new ClassPathResource("db/migration/V3__normalize_emails.sql")
                .getContentAsString(StandardCharsets.UTF_8));

        assertThat(count(single)).isZero();
        assertThat(count(single.toLowerCase())).isEqualTo(1);
        assertThat(count(twin)).isEqualTo(1);
        assertThat(count(twin.toLowerCase())).isEqualTo(1);
        login(twin).andExpect(status().isOk());
        login(twin.toLowerCase()).andExpect(status().isOk());
    }

    @Test
    void organizationName_needsALetterOrNumber_inAnyScript() throws Exception {
        register("###", unique("a") + "@test.com", "password1", "OWNER").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("at least one letter or number")));
        register("农场", unique("b") + "@test.com", "password1", "OWNER").andExpect(status().isCreated());
        register("مزرعة", unique("c") + "@test.com", "password1", "OWNER").andExpect(status().isCreated());
    }

    @Test
    void tooLongText_namesTheField() throws Exception {
        send(post("/api/farms"), seller, Map.of("name", "n".repeat(256), "location", "L", "sizeHectares", 1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name", containsString("at most 255")));
        register(unique("Org"), unique("p") + "@test.com", "p".repeat(73), "OWNER")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password", containsString("at most 72")));
    }

    @Test
    void impossibleDates_areRefused() throws Exception {
        Map<String, Object> crop = Map.of("farmId", farm, "cropName", "Maize", "status", "PLANTED",
                "plantingDate", "2026-05-01", "expectedHarvestDate", "2026-04-01");
        send(post("/api/crops"), seller, crop).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("before the planting date")));

        send(post("/api/finance/expenses"), seller, expense("9999-12-31")).andExpect(status().isBadRequest());
        send(post("/api/finance/expenses"), seller, expense("0202-01-01")).andExpect(status().isBadRequest());
        send(post("/api/finance/expenses"), seller, expense(LocalDate.now().plusDays(5).toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Date cannot be in the future"));
        send(post("/api/finance/expenses"), seller, expense(LocalDate.now().toString())).andExpect(status().isCreated());
    }

    @Test
    void fractionalAnimals_areRefused_notTruncated() throws Exception {
        send(post("/api/livestock"), seller, Map.of("farmId", farm, "species", "Goat", "quantity", 2.7))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("quantity")));
    }

    @Test
    void deletingAFarmInUse_saysWhy() throws Exception {
        send(post("/api/finance/expenses"), seller, expense("2026-01-01")).andExpect(status().isCreated());
        send(delete("/api/farms/" + farm), seller, null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("still has crops")));
        send(get("/api/farms/" + farm), seller, null).andExpect(status().isOk());
    }

    @Test
    void listing_mustUseTheSellersOwnFarm() throws Exception {
        String other = token(register(unique("Org"), unique("o") + "@test.com", "password1", "OWNER"));
        send(post("/api/marketplace/listings"), other, listing(farm, 1)).andExpect(status().isNotFound());
        send(post("/api/marketplace/listings"), seller, listing(farm, 1)).andExpect(status().isCreated());
        send(post("/api/marketplace/listings"), other, listing(null, 1)).andExpect(status().isCreated());
    }

    @Test
    void orderWorthNothing_isRefused() throws Exception {
        String buyer = token(register(unique("Org"), unique("b") + "@test.com", "password1", "BUYER"));
        long cheap = id(send(post("/api/marketplace/listings"), seller, listing(null, 0.01)));
        send(post("/api/marketplace/orders"), buyer, Map.of("listingId", cheap, "quantity", 0.01))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("below")));
        send(post("/api/marketplace/orders"), buyer, Map.of("listingId", cheap, "quantity", 1))
                .andExpect(status().isCreated());
    }

    @Test
    void missingToken_getsTheStandardErrorBody() throws Exception {
        mockMvc.perform(get("/api/farms")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message", containsString("log in again")));
    }

    @Test
    void unconfiguredWeather_doesNotLeakSetupDetails() throws Exception {
        send(get("/api/farms/" + farm + "/weather"), seller, null).andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value("Weather is not available right now"));
    }

    private Map<String, Object> expense(String date) {
        return Map.of("farmId", farm, "category", "Seeds", "amount", 100, "date", date);
    }

    private Map<String, Object> listing(Long farmId, double price) {
        Map<String, Object> body = new HashMap<>(Map.of("produceName", "Maize", "pricePerUnit", price,
                "unit", "kg", "quantityAvailable", 10));
        body.put("farmId", farmId);
        return body;
    }

    private Integer count(String email) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email);
    }

    private ResultActions register(String org, String email, String password, String role) throws Exception {
        return send(post("/api/auth/register"), null, Map.of("organizationName", org, "email", email,
                "password", password, "fullName", "Test User", "role", role));
    }

    private ResultActions login(String email) throws Exception {
        return send(post("/api/auth/login"), null, Map.of("email", email, "password", "password1"));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String token, Object body) throws Exception {
        if (token != null) {
            request.header("Authorization", token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        }
        return mockMvc.perform(request);
    }

    private String token(ResultActions result) throws Exception {
        return "Bearer " + objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("token").asText();
    }

    private long id(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("id").asLong();
    }

    private static String unique(String prefix) {
        return prefix + UUID.randomUUID().toString().substring(0, 8);
    }
}
