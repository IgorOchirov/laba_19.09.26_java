package bank.http;

import bank.dto.RateDto;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Этапы 8-9: HTTP GET и разбор JSON-ответа в DTO.
 */
public class ExternalRatesClient {

    private final HttpClient client;
    private final ObjectMapper mapper;

    public ExternalRatesClient() {
        this(HttpClient.newHttpClient(), new ObjectMapper());
    }

    public ExternalRatesClient(HttpClient client, ObjectMapper mapper) {
        this.client = Objects.requireNonNull(client, "HTTP client must not be null");
        this.mapper = Objects.requireNonNull(mapper, "Mapper must not be null");
    }

    public String get(String url) throws IOException, InterruptedException {
        Objects.requireNonNull(url, "URL must not be null");

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .build();

        HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );

        if (response.statusCode() / 100 != 2) {
            throw new IllegalStateException(
                    "HTTP error: " + response.statusCode());
        }

        return response.body();
    }

    public RateDto getRate(String url) throws IOException, InterruptedException {
        String body = get(url);
        return mapper.readValue(body, RateDto.class);
    }
}
