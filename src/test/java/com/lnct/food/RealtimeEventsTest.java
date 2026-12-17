package com.lnct.food;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Real-time test with real HTTP connections: three "browsers" (a visitor, a donor and an NGO) keep the live
 * stream open while the donor and the NGO act. We check who receives which message.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RealtimeEventsTest {

    @LocalServerPort int port;
    private final ObjectMapper json = new ObjectMapper();

    private HttpClient browser() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager()).build();   // keeps the session cookie
    }

    private String base() {
        return "http://localhost:" + port;
    }

    private HttpResponse<String> send(HttpClient c, String method, String path, String body) throws Exception {
        var b = HttpRequest.newBuilder(URI.create(base() + path)).header("Content-Type", "application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        return c.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    /** Opens /api/events like EventSource does and collects every line the server sends. */
    private BlockingQueue<String> listen(HttpClient c) {
        BlockingQueue<String> lines = new LinkedBlockingQueue<>();
        HttpRequest req = HttpRequest.newBuilder(URI.create(base() + "/api/events")).header("Accept", "text/event-stream").build();
        c.sendAsync(req, HttpResponse.BodyHandlers.ofLines()).thenAccept(r -> r.body().forEach(lines::add));
        return lines;
    }

    /** Waits up to 5 seconds for a line containing the text; null if it never arrives. */
    private String awaitLine(BlockingQueue<String> q, String contains, long seconds) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        while (System.nanoTime() < end) {
            String line = q.poll(200, TimeUnit.MILLISECONDS);
            if (line != null && line.contains(contains)) {
                return line;
            }
        }
        return null;
    }

    private HttpClient registerAndLogin(String role, String email) throws Exception {
        String api = role.equals("DONOR") ? "/api/donors" : "/api/ngos";
        String extra = role.equals("DONOR") ? "\"donorType\":\"HOTEL\"," : "\"registrationNumber\":\"R-" + UUID.randomUUID() + "\",";
        assertThat(send(browser(), "POST", api, "{\"name\":\"Live " + role + "\"," + extra + "\"email\":\"" + email
                + "\",\"password\":\"secret123\",\"phone\":\"9876543210\",\"address\":\"Bhopal\"}").statusCode()).isEqualTo(201);
        HttpClient c = browser();
        assertThat(send(c, "POST", "/api/auth/login", "{\"role\":\"" + role + "\",\"email\":\"" + email
                + "\",\"password\":\"secret123\"}").statusCode()).isEqualTo(200);
        return c;
    }

    @Test
    void everyoneIsUpdatedInRealTime() throws Exception {
        String id = UUID.randomUUID().toString().substring(0, 8);
        HttpClient donor = registerAndLogin("DONOR", "d" + id + "@t.com");
        HttpClient ngo = registerAndLogin("NGO", "n" + id + "@t.com");
        HttpClient visitor = browser();                                   // not logged in

        BlockingQueue<String> donorLive = listen(donor), ngoLive = listen(ngo), visitorLive = listen(visitor);
        assertThat(awaitLine(donorLive, "event:hello", 5)).isNotNull();
        assertThat(awaitLine(ngoLive, "event:hello", 5)).isNotNull();
        assertThat(awaitLine(visitorLive, "event:hello", 5)).isNotNull();
        assertThat(awaitLine(visitorLive, "\"online\":3", 5)).as("presence counter").isNotNull();

        // 1. donor posts food -> everybody gets "change", only NGOs get the pop-up
        String expiry = LocalDateTime.now().plusHours(2).withNano(0).toString();
        HttpResponse<String> posted = send(donor, "POST", "/api/donations", "{\"foodType\":\"Live Biryani\",\"quantity\":30,"
                + "\"pickupLocation\":\"MP Nagar\",\"expiryTime\":\"" + expiry + "\"}");
        assertThat(posted.statusCode()).isEqualTo(201);
        JsonNode donation = json.readTree(posted.body());
        long donationId = donation.get("id").asLong();
        assertThat(awaitLine(visitorLive, "DONATION_POSTED", 5)).as("visitor sees the change").isNotNull();
        assertThat(awaitLine(ngoLive, "New food available: 30 servings of Live Biryani", 5)).as("NGO pop-up").isNotNull();
        assertThat(awaitLine(donorLive, "New food available", 1)).as("donor does not get the NGO pop-up").isNull();

        // 2. NGO requests -> the donor is told
        assertThat(send(ngo, "POST", "/api/donations/" + donationId + "/request", "{\"message\":\"coming\"}").statusCode()).isEqualTo(201);
        assertThat(awaitLine(donorLive, "requested your Live Biryani", 5)).as("donor pop-up").isNotNull();
        assertThat(awaitLine(visitorLive, "REQUEST_CREATED", 5)).isNotNull();
        long requestId = json.readTree(send(donor, "GET", "/api/donations/" + donationId + "/requests", null).body()).get(0).get("id").asLong();

        // 3. donor accepts -> the NGO is told
        assertThat(send(donor, "PUT", "/api/donations/" + donationId + "/status",
                "{\"status\":\"ACCEPTED\",\"requestId\":" + requestId + "}").statusCode()).isEqualTo(200);
        assertThat(awaitLine(ngoLive, "accepted your request for Live Biryani", 5)).as("NGO pop-up").isNotNull();
        assertThat(awaitLine(visitorLive, "REQUEST_ACCEPTED", 5)).isNotNull();

        // 4. pickup confirmed -> the NGO is told
        assertThat(send(donor, "PUT", "/api/donations/" + donationId + "/status", "{\"status\":\"COLLECTED\"}").statusCode()).isEqualTo(200);
        assertThat(awaitLine(ngoLive, "Pickup confirmed for Live Biryani", 5)).as("NGO pop-up").isNotNull();
        assertThat(awaitLine(visitorLive, "DONATION_COLLECTED", 5)).isNotNull();
    }

    @Test
    void rejectionIsPushedToTheNgo() throws Exception {
        String id = UUID.randomUUID().toString().substring(0, 8);
        HttpClient donor = registerAndLogin("DONOR", "d" + id + "@t.com");
        HttpClient ngo = registerAndLogin("NGO", "n" + id + "@t.com");
        BlockingQueue<String> ngoLive = listen(ngo);
        assertThat(awaitLine(ngoLive, "event:hello", 5)).isNotNull();

        String expiry = LocalDateTime.now().plusHours(2).withNano(0).toString();
        long donationId = json.readTree(send(donor, "POST", "/api/donations", "{\"foodType\":\"Live Rice\",\"quantity\":10,"
                + "\"pickupLocation\":\"X\",\"expiryTime\":\"" + expiry + "\"}").body()).get("id").asLong();
        send(ngo, "POST", "/api/donations/" + donationId + "/request", "{}");
        assertThat(send(donor, "PUT", "/api/donations/" + donationId + "/status", "{\"status\":\"AVAILABLE\"}").statusCode()).isEqualTo(200);
        assertThat(awaitLine(ngoLive, "rejected your request for Live Rice", 5)).isNotNull();
    }

    @Test
    void pollingFallbackDeliversTheSameMessages() throws Exception {
        String id = UUID.randomUUID().toString().substring(0, 8);
        HttpClient donor = registerAndLogin("DONOR", "d" + id + "@t.com");
        HttpClient ngo = registerAndLogin("NGO", "n" + id + "@t.com");
        HttpClient visitor = browser();

        // first poll only returns where the counter is
        long ngoSeq = json.readTree(send(ngo, "GET", "/api/events/poll?after=-1&cid=ngo1", null).body()).get("latest").asLong();
        long visitorSeq = json.readTree(send(visitor, "GET", "/api/events/poll?after=-1&cid=vis1", null).body()).get("latest").asLong();

        String expiry = LocalDateTime.now().plusHours(2).withNano(0).toString();
        send(donor, "POST", "/api/donations", "{\"foodType\":\"Polled Dal\",\"quantity\":12,\"pickupLocation\":\"X\",\"expiryTime\":\"" + expiry + "\"}");

        String forNgo = send(ngo, "GET", "/api/events/poll?after=" + ngoSeq + "&cid=ngo1", null).body();
        assertThat(forNgo).contains("DONATION_POSTED").contains("New food available: 12 servings of Polled Dal");
        assertThat(json.readTree(forNgo).get("online").asInt()).isGreaterThanOrEqualTo(2);       // both pollers counted

        // the anonymous visitor sees the change but not the NGO-only pop-up
        String forVisitor = send(visitor, "GET", "/api/events/poll?after=" + visitorSeq + "&cid=vis1", null).body();
        assertThat(forVisitor).contains("DONATION_POSTED").doesNotContain("New food available");
    }
}
