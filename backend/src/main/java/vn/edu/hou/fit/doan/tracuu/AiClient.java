package vn.edu.hou.fit.doan.tracuu;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Gọi dịch vụ AI theo giao thức kiểu OpenAI (dịch vụ đám mây hoặc Ollama chạy tại máy).
 * Không cấu hình hoặc gọi lỗi thì trả về rỗng để hệ thống chạy tiếp bằng cách không dùng AI.
 */
@Component
public class AiClient {
    private static final Logger LOG = LoggerFactory.getLogger(AiClient.class);
    private final String model, embedModel;
    private final RestClient http, quick;
    private static final int EMBED_SECONDS = 10; // so nghĩa chỉ là phần thêm, không để người dùng chờ lâu
    /** Ngắt mạch: lỗi liên tiếp nhiều lần thì tạm không gọi để người dùng khỏi phải chờ (NFR-09). */
    private static final int MAX_FAILURES = 3;
    private static final long OPEN_MILLIS = 60_000;
    /** Mỗi loại lời gọi một ngắt mạch: so nghĩa chậm không khóa trợ lý phản biện. */
    private static final class Breaker { int failures; long openUntil; }
    private final Breaker chatBreaker = new Breaker(), embedBreaker = new Breaker();

    public AiClient(@Value("${app.ai.base-url:}") String baseUrl, @Value("${app.ai.api-key:}") String apiKey,
                    @Value("${app.ai.model:}") String model, @Value("${app.ai.embed-model:}") String embedModel,
                    @Value("${app.ai.timeout-seconds:15}") int timeout) {
        this.model = model;
        this.embedModel = embedModel;
        if (baseUrl.isBlank()) {
            this.http = this.quick = null;
            return;
        }
        this.http = client(baseUrl, apiKey, timeout);
        this.quick = client(baseUrl, apiKey, Math.min(timeout, EMBED_SECONDS));
    }

    private static RestClient client(String baseUrl, String apiKey, int timeout) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(timeout)); // NFR-09: chậm quá thì bỏ qua phần AI
        var builder = RestClient.builder().baseUrl(baseUrl).requestFactory(new BufferingClientHttpRequestFactory(factory)); // gửi kèm Content-Length
        if (!apiKey.isBlank()) builder.defaultHeader("Authorization", "Bearer " + apiKey);
        return builder.build();
    }

    private Optional<JsonNode> post(RestClient http, Breaker breaker, String path, Object body) {
        if (isOpen(breaker)) return Optional.empty();
        try {
            var result = Optional.ofNullable(http.post().uri(path).contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(JsonNode.class));
            record(breaker, true);
            return result;
        } catch (Exception e) {
            LOG.warn("Không gọi được dịch vụ AI: {}", e.getMessage());
            record(breaker, false);
            return Optional.empty();
        }
    }

    private synchronized boolean isOpen(Breaker b) { return System.currentTimeMillis() < b.openUntil; }

    private synchronized void record(Breaker b, boolean ok) {
        b.failures = ok ? 0 : b.failures + 1;
        if (b.failures >= MAX_FAILURES) {
            b.openUntil = System.currentTimeMillis() + OPEN_MILLIS;
            b.failures = MAX_FAILURES - 1; // hết thời gian nghỉ thì thử một lần, lỗi nữa là nghỉ tiếp
        }
    }

    public Optional<String> chat(String system, String user) {
        if (http == null || model.isBlank()) return Optional.empty();
        var messages = List.of(Map.of("role", "system", "content", system), Map.of("role", "user", "content", user));
        return post(http, chatBreaker, "/chat/completions", Map.of("model", model, "messages", messages, "response_format", Map.of("type", "json_object")))
                .map(j -> j.at("/choices/0/message/content").asText("")).filter(s -> !s.isBlank());
    }

    public Optional<List<Double>> embed(String text) {
        if (http == null || embedModel.isBlank()) return Optional.empty();
        return post(quick, embedBreaker, "/embeddings", Map.of("model", embedModel, "input", text)).map(j -> {
            List<Double> v = new ArrayList<>();
            j.at("/data/0/embedding").forEach(x -> v.add(x.asDouble()));
            return v;
        }).filter(v -> !v.isEmpty());
    }
}
