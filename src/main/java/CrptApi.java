import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import com.fasterxml.jackson.databind.ObjectMapper;

public class CrptApi {

    private final HttpClient httpClient;
    private final String baseUrl;
    private final String token;
    private final int requestLimit;
    private final long intervalMillis;
    private int requestCount = 0;
    private long startTime = System.currentTimeMillis();

    public CrptApi(TimeUnit timeUnit, int requestLimit, String baseUrl, String token) {
        this.httpClient = HttpClient.newHttpClient();
        this.baseUrl = baseUrl;
        this.token = token;
        this.requestLimit = requestLimit;
        this.intervalMillis = timeUnit.toMillis(1);
    }

    public String createIntroduceGoodsRf(IntroduceGoodsRfDoc document, String signature)
            throws IOException, InterruptedException {
        Objects.requireNonNull(document);
        Objects.requireNonNull(signature);

        waitForSlot();

        ObjectMapper mapper = new ObjectMapper();
        String body = mapper.writeValueAsString(document);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/api/v3/lk/documents/send"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + token)
                .header("X-Signature", signature)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new RuntimeException("Ошибка: " + response.statusCode() + " " + response.body());
        }

        return response.body();
    }

    private synchronized void waitForSlot() throws InterruptedException {
        long now = System.currentTimeMillis();
        if (now - startTime > intervalMillis) {
            startTime = now;
            requestCount = 0;
        }
        if (requestCount >= requestLimit) {
            long wait = intervalMillis - (now - startTime);
            if (wait > 0) {
                Thread.sleep(wait);
            }
            startTime = System.currentTimeMillis();
            requestCount = 0;
        }
        requestCount++;
    }

    public static class IntroduceGoodsRfDoc {
        public Description description;
        public String doc_type;
        public String owner_inn;
        public String participant_inn;
        public String producer_inn;
        public String production_date;
        public String production_type;
        public java.util.List<Product> products;

        public static class Description {
            public String participantInn;
        }

        public static class Product {
            public String certificate_document;
            public String certificate_document_date;
            public String certificate_document_number;
            public String tnved_code;
            public String uit_code;
            public String uitu_code;
        }
    }
}
