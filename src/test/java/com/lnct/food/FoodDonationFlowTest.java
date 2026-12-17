package com.lnct.food;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end API tests against a real (in-memory) database.
 * Every user really registers and logs in (BCrypt password + session cookie), exactly like the web page does.
 */
@SpringBootTest
@AutoConfigureMockMvc
class FoodDonationFlowTest {

    private static final String PASSWORD = "secret123";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    /** A registered and logged-in donor or NGO. */
    private record Account(long id, String email, MockHttpSession session) {
    }

    private String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private JsonNode send(MockHttpServletRequestBuilder req, MockHttpSession session, int expected) throws Exception {
        if (session != null) {
            req = req.session(session);
        }
        String body = mvc.perform(req).andExpect(status().is(expected)).andReturn().getResponse().getContentAsString();
        return body.isEmpty() ? null : json.readTree(body);
    }

    private JsonNode postJson(String url, String body, MockHttpSession s, int expected) throws Exception {
        return send(post(url).contentType(MediaType.APPLICATION_JSON).content(body), s, expected);
    }

    private JsonNode putJson(String url, String body, MockHttpSession s, int expected) throws Exception {
        return send(put(url).contentType(MediaType.APPLICATION_JSON).content(body), s, expected);
    }

    private MockHttpSession login(String role, String email, String password, int expected) throws Exception {
        var result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"" + role + "\",\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().is(expected)).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private Account donor() throws Exception {
        String email = "d" + uid() + "@t.com";
        long id = postJson("/api/donors", "{\"name\":\"Test Hotel\",\"donorType\":\"HOTEL\",\"email\":\"" + email
                + "\",\"password\":\"" + PASSWORD + "\",\"phone\":\"9876543210\",\"address\":\"Bhopal\"}", null, 201)
                .get("id").asLong();
        return new Account(id, email, login("DONOR", email, PASSWORD, 200));
    }

    private Account ngo() throws Exception {
        String email = "n" + uid() + "@t.com";
        long id = postJson("/api/ngos", "{\"name\":\"Test NGO\",\"registrationNumber\":\"REG-" + uid()
                + "\",\"email\":\"" + email + "\",\"password\":\"" + PASSWORD
                + "\",\"phone\":\"9123456780\",\"address\":\"Bhopal\"}", null, 201).get("id").asLong();
        return new Account(id, email, login("NGO", email, PASSWORD, 200));
    }

    private long donation(Account donor, int qty, LocalDateTime expiry) throws Exception {
        return postJson("/api/donations", "{\"foodType\":\"Cooked meals\",\"description\":\"rice and dal\",\"quantity\":"
                + qty + ",\"pickupLocation\":\"MP Nagar\",\"expiryTime\":\"" + expiry.withNano(0) + "\"}",
                donor.session(), 201).get("id").asLong();
    }

    private long request(long donationId, Account ngo, int expected) throws Exception {
        JsonNode r = postJson("/api/donations/" + donationId + "/request",
                "{\"message\":\"We can collect in 30 min\"}", ngo.session(), expected);
        return expected == 201 ? r.get("id").asLong() : -1;
    }

    private String statusOf(long donationId) throws Exception {
        return send(get("/api/donations/" + donationId), null, 200).get("status").asText();
    }

    // ------------------------------------------------------------------ authentication & roles

    @Test
    void passwordsAreHashedAndLoginChecksThem() throws Exception {
        Account d = donor();
        login("DONOR", d.email(), "wrong-password", 401);
        login("DONOR", "nobody@nowhere.com", PASSWORD, 401);
        login("NGO", d.email(), PASSWORD, 401);                       // a donor's login does not work as an NGO
        assertThat(send(get("/api/auth/me"), d.session(), 200).get("role").asText()).isEqualTo("DONOR");
        assertThat(send(get("/api/auth/me"), null, 200)).isNull();          // anonymous visitor: empty answer
        mvc.perform(post("/api/auth/logout").session(d.session())).andExpect(status().isOk());
    }

    @Test
    void rolesAreEnforced() throws Exception {
        Account donor = donor(), ngo = ngo();
        String body = "{\"foodType\":\"Rice\",\"quantity\":5,\"pickupLocation\":\"X\",\"expiryTime\":\""
                + LocalDateTime.now().plusHours(1).withNano(0) + "\"}";
        postJson("/api/donations", body, null, 401);                  // not logged in
        postJson("/api/donations", body, ngo.session(), 403);         // an NGO cannot post food
        long id = donation(donor, 5, LocalDateTime.now().plusHours(1));
        postJson("/api/donations/" + id + "/request", "{}", donor.session(), 403);   // a donor cannot request food
        postJson("/api/donations/" + id + "/request", "{}", null, 401);
        send(get("/api/donors/" + donor.id() + "/donations"), ngo.session(), 403);
        send(get("/api/ngos/" + ngo.id() + "/requests"), donor.session(), 403);
        // you cannot read somebody else's data even with the right role
        send(get("/api/donors/" + (donor.id() + 1000) + "/donations"), donor.session(), 403);
    }

    // ------------------------------------------------------------------ registration & validation

    @Test
    void registrationValidatesAndRejectsDuplicates() throws Exception {
        postJson("/api/donors", "{\"name\":\"\",\"donorType\":null,\"email\":\"x\",\"password\":\"1\",\"phone\":\"1\",\"address\":\"\"}", null, 400);
        String body = "{\"name\":\"Dup\",\"donorType\":\"RESTAURANT\",\"email\":\"dup" + uid()
                + "@t.com\",\"password\":\"secret123\",\"phone\":\"9876543210\",\"address\":\"Bhopal\"}";
        postJson("/api/donors", body, null, 201);
        postJson("/api/donors", body, null, 409);

        String ngoBody = "{\"name\":\"N\",\"registrationNumber\":\"R-" + uid() + "\",\"email\":\"n" + uid()
                + "@t.com\",\"password\":\"secret123\",\"phone\":\"9876543210\",\"address\":\"Bhopal\"}";
        postJson("/api/ngos", ngoBody, null, 201);
        postJson("/api/ngos", ngoBody, null, 409);
    }

    @Test
    void donationValidation() throws Exception {
        Account donor = donor();
        String expired = LocalDateTime.now().minusHours(1).withNano(0).toString();
        String future = LocalDateTime.now().plusHours(1).withNano(0).toString();
        postJson("/api/donations", "{\"foodType\":\"Rice\",\"quantity\":10,\"pickupLocation\":\"X\",\"expiryTime\":\"" + expired + "\"}", donor.session(), 400);
        postJson("/api/donations", "{\"foodType\":\"Rice\",\"quantity\":0,\"pickupLocation\":\"X\",\"expiryTime\":\"" + future + "\"}", donor.session(), 400);
        postJson("/api/donations", "{\"quantity\":5,\"pickupLocation\":\"X\",\"expiryTime\":\"" + future + "\"}", donor.session(), 400);
    }

    // ------------------------------------------------------------------ the main flow

    @Test
    void fullLifecycleRequestAcceptCollect() throws Exception {
        Account donor = donor(), ngoA = ngo(), ngoB = ngo();
        long donation = donation(donor, 50, LocalDateTime.now().plusHours(3));
        assertThat(statusOf(donation)).isEqualTo("AVAILABLE");

        JsonNode available = send(get("/api/donations/available"), null, 200);          // public list
        assertThat(available.findValuesAsText("id")).contains(String.valueOf(donation));

        long reqA = request(donation, ngoA, 201);
        long reqB = request(donation, ngoB, 201);
        request(donation, ngoA, 409);                                                   // duplicate pending request
        assertThat(statusOf(donation)).isEqualTo("REQUESTED");
        assertThat(send(get("/api/donations/" + donation + "/requests"), donor.session(), 200)).hasSize(2);

        Account stranger = donor();                                                     // another donor: not the owner
        putJson("/api/donations/" + donation + "/status",
                "{\"status\":\"ACCEPTED\",\"requestId\":" + reqA + "}", stranger.session(), 403);
        send(get("/api/donations/" + donation + "/requests"), stranger.session(), 403);
        putJson("/api/donations/" + donation + "/status", "{\"status\":\"COLLECTED\"}", donor.session(), 409);  // skip a step
        putJson("/api/donations/" + donation + "/status", "{\"status\":\"ACCEPTED\"}", donor.session(), 400);   // which one?

        send(put("/api/requests/" + reqB + "/reject"), donor.session(), 200);
        assertThat(statusOf(donation)).isEqualTo("REQUESTED");

        JsonNode accepted = putJson("/api/donations/" + donation + "/status",
                "{\"status\":\"ACCEPTED\",\"requestId\":" + reqA + "}", donor.session(), 200);
        assertThat(accepted.get("status").asText()).isEqualTo("ACCEPTED");
        assertThat(accepted.get("acceptedNgoId").asLong()).isEqualTo(ngoA.id());
        assertThat(accepted.get("donorPhone").asText()).isEqualTo("9876543210");        // shared only after accept
        request(donation, ngoB, 409);
        assertThat(send(get("/api/donations/available"), null, 200).findValuesAsText("id"))
                .doesNotContain(String.valueOf(donation));

        assertThat(send(get("/api/ngos/" + ngoA.id() + "/requests"), ngoA.session(), 200).get(0).get("status").asText()).isEqualTo("ACCEPTED");
        assertThat(send(get("/api/ngos/" + ngoB.id() + "/requests"), ngoB.session(), 200).get(0).get("status").asText()).isEqualTo("REJECTED");

        JsonNode collected = putJson("/api/donations/" + donation + "/status", "{\"status\":\"COLLECTED\"}", donor.session(), 200);
        assertThat(collected.get("status").asText()).isEqualTo("COLLECTED");
        assertThat(collected.get("collectedAt").isNull()).isFalse();

        JsonNode stats = send(get("/api/donations/statistics"), null, 200);
        assertThat(stats.get("collectedQuantity").asLong()).isGreaterThanOrEqualTo(50);

        JsonNode board = send(get("/api/donations/leaderboard"), null, 200);
        assertThat(board.get("topDonors").findValuesAsText("name")).contains("Test Hotel");
        assertThat(board.get("topNgos").findValuesAsText("name")).contains("Test NGO");
    }

    @Test
    void rejectingTheOnlyRequestReopensTheDonation() throws Exception {
        Account donor = donor(), ngo = ngo();
        long donation = donation(donor, 20, LocalDateTime.now().plusHours(2));
        request(donation, ngo, 201);
        assertThat(statusOf(donation)).isEqualTo("REQUESTED");

        JsonNode back = putJson("/api/donations/" + donation + "/status", "{\"status\":\"AVAILABLE\"}", donor.session(), 200);
        assertThat(back.get("status").asText()).isEqualTo("AVAILABLE");
        assertThat(send(get("/api/donations/available"), null, 200).findValuesAsText("id")).contains(String.valueOf(donation));
        request(donation, ngo, 201);                                                     // may ask again after rejection
        putJson("/api/donations/" + donation + "/status", "{\"status\":\"REQUESTED\"}", donor.session(), 400);
    }

    @Test
    void donorSeesOwnDonationsAndFiltersWork() throws Exception {
        Account donor = donor();
        donation(donor, 5, LocalDateTime.now().plusHours(1));
        donation(donor, 7, LocalDateTime.now().plusHours(2));
        assertThat(send(get("/api/donors/" + donor.id() + "/donations"), donor.session(), 200)).hasSize(2);
        assertThat(send(get("/api/donations").param("status", "AVAILABLE"), null, 200).size()).isGreaterThanOrEqualTo(2);
        send(get("/api/donations").param("status", "BOGUS"), null, 400);
        send(get("/api/donations/987654"), null, 404);
    }
}
