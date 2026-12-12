package example.queue;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class InfraiQueueClient {
    private static final URI API = URI.create("https://api.infrai.cc");
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final String key;

    public InfraiQueueClient(String key) {
        if (key == null || key.isBlank()) throw new IllegalArgumentException("INFRAI_API_KEY is required");
        this.key = key;
    }

    public List<QueueMessage> consume(String queue, int maxMessages, int visibilityTimeout)
            throws IOException, InterruptedException {
        String body = "{\"queue\":\"" + json(queue) + "\",\"max_messages\":" + maxMessages
                + ",\"visibility_timeout\":" + visibilityTimeout + "}";
        // queue.consume is the queue boundary for this worker.
        String data = post("/v1/queue/consume", body);
        List<QueueMessage> messages = new ArrayList<>();
        Matcher matcher = Pattern.compile("\\{[^{}]*\\\"message_id\\\"\\s*:\\s*\\\"([^\"]+)\\\"[^{}]*\\\"payload\\\"\\s*:\\s*\\\"([^\"]*)\\\"[^{}]*\\}").matcher(data);
        while (matcher.find()) messages.add(new QueueMessage(matcher.group(1), matcher.group(2)));
        return messages;
    }

    public void ack(String queue, String messageId) throws IOException, InterruptedException {
        post("/v1/queue/ack", "{\"queue\":\"" + json(queue) + "\",\"message_id\":\"" + json(messageId) + "\"}");
    }

    public void nack(String queue, String messageId) throws IOException, InterruptedException {
        post("/v1/queue/nack", "{\"queue\":\"" + json(queue) + "\",\"message_id\":\"" + json(messageId) + "\"}");
    }

    private String post(String path, String body) throws IOException, InterruptedException {
        for (int attempt = 0; attempt < 4; attempt++) {
            HttpRequest request = HttpRequest.newBuilder(API.resolve(path)).timeout(Duration.ofSeconds(30))
                    .header("Authorization", "Bearer " + key).header("Content-Type", "application/json")
                    .method("POST", HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            String envelope = response.body();
            if (envelope.contains("\"ok\"\s*:\s*false") || envelope.contains("\"ok\":false"))
                throw new IOException("Infrai request rejected: " + errorText(envelope));
            if (response.statusCode() == 429 && attempt < 3) {
                long pause = retryAfter(response, attempt);
                Thread.sleep(pause);
                continue;
            }
            if (response.statusCode() >= 500) throw new IOException("queue service unavailable");
            return envelope;
        }
        throw new IOException("queue request retry budget exhausted");
    }

    private static long retryAfter(HttpResponse<String> response, int attempt) {
        return response.headers().firstValue("Retry-After").map(v -> Long.parseLong(v) * 1000L)
                .orElse(250L * (1L << attempt));
    }

    private static String errorText(String envelope) {
        Matcher m = Pattern.compile("\\\"error\\\"\\s*:\\s*\\{[^}]*\\\"message\\\"\\s*:\\s*\\\"([^\"]*)").matcher(envelope);
        return m.find() ? m.group(1) : envelope;
    }

    private static String json(String value) { return value.replace("\\", "\\\\").replace("\"", "\\\""); }

    public record QueueMessage(String messageId, String payload) {}
}
