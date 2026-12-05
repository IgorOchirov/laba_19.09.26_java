package bank;

import bank.dto.RateDto;
import bank.http.ExternalRatesClient;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этапы 8-9: HTTP GET, проверка статуса и разбор JSON в RateDto.
 */
class ExternalRatesClientTest {

    private static final String RATE_JSON = "{\"currency\":\"USD\",\"value\":92.5}";

    private HttpServer server;
    private String baseUrl;
    private final ExternalRatesClient client = new ExternalRatesClient();

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/rate", exchange -> respond(exchange, 200, RATE_JSON));
        server.createContext("/error", exchange -> respond(exchange, 503, "{\"error\":\"unavailable\"}"));
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void getReturnsResponseBody() throws Exception {
        assertEquals(RATE_JSON, client.get(baseUrl + "/rate"));
    }

    @Test
    void non2xxStatusThrows() {
        IllegalStateException failure = assertThrows(
                IllegalStateException.class, () -> client.get(baseUrl + "/error"));

        assertAll(
                () -> assertTrue(failure.getMessage().contains("HTTP error")),
                () -> assertTrue(failure.getMessage().contains("503"))
        );
    }

    @Test
    void getRateParsesJsonIntoDto() throws Exception {
        RateDto rate = client.getRate(baseUrl + "/rate");

        assertEquals(new RateDto("USD", 92.5), rate);
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }
}
