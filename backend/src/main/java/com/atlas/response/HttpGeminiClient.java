package com.atlas.response;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

@Component
public class HttpGeminiClient implements GeminiClient {
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();
    private final String apiKey;
    private final String model;

    public HttpGeminiClient(ObjectMapper json,
            @Value("${atlas.gemini-api-key:}") String apiKey,
            @Value("${atlas.gemini-model:gemini-2.5-flash}") String model) {
        this.json = json;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
    }

    public String modelName() {
        return model;
    }

    @Override
    public boolean isConfigured() {
        return StringUtils.hasText(apiKey);
    }

    @Override
    public String generate(String questionText, List<KnowledgeExcerpt> excerpts) {
        if (!isConfigured()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "GEMINI_API_KEY is not configured. Add it to backend/.env and restart.");
        }
        String evidence = excerpts.stream()
            .map(item -> "ID: " + item.id() + "\nTitle: " + item.title() + "\nCategory: " + item.category()
                + "\nContent:\n" + item.content())
            .collect(Collectors.joining("\n\n---\n\n"));
        String prompt = """
            You are drafting an RFP questionnaire answer for an enterprise response team.
            Use only the provided knowledge excerpts. Do not invent company facts.
            If evidence is weak or missing, say what is unknown and keep the draft conservative.
            Write a clear plain-text draft answer suitable for human review. Do not use markdown headings.

            Question:
            %s

            Knowledge excerpts:
            %s
            """.formatted(questionText, evidence.isBlank() ? "(none)" : evidence);
        try {
            var body = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                "generationConfig", Map.of("temperature", 0.2, "maxOutputTokens", 2048));
            var request = HttpRequest.newBuilder()
                .uri(URI.create("https://generativelanguage.googleapis.com/v1beta/models/"
                    + model + ":generateContent?key=" + apiKey))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Gemini request failed (" + response.statusCode() + ") for model '" + model
                        + "'. Check GEMINI_API_KEY and GEMINI_MODEL in backend/.env.");
            }
            JsonNode root = json.readTree(response.body());
            JsonNode text = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");
            if (!text.isTextual() || text.asText().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Gemini returned an empty answer.");
            }
            return text.asText().trim();
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Gemini request could not be completed.");
        }
    }
}
