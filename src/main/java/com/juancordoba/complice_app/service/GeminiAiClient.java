package com.juancordoba.complice_app.service;

import com.juancordoba.complice_app.dto.ChatMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Implementación con la API de Gemini (generateContent), pidiendo la respuesta en JSON con schema
@Component
public class GeminiAiClient implements AiClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiAiClient.class);

    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(4);

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${gemini.api.key}")
    private String apiKey;

    @Value("${gemini.model}")
    private String model;

    public GeminiAiClient(ObjectMapper objectMapper) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        this.restTemplate = new RestTemplate(requestFactory);
        this.objectMapper = objectMapper;
    }

    @Override
    public Optional<String> generateJson(String systemPrompt, List<ChatMessage> messages, Map<String, Object> schema) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("GEMINI_API_KEY no está configurada: se omite la llamada a la IA");
            return Optional.empty();
        }

        try {
            Map<String, Object> body = Map.of(
                    "systemInstruction", Map.of("parts", List.of(Map.of("text", systemPrompt))),
                    "contents", toContents(messages),
                    "generationConfig", Map.of(
                            "responseMimeType", "application/json",
                            "responseSchema", schema));

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("x-goog-api-key", apiKey);

            String response = restTemplate.postForObject(BASE_URL + model + ":generateContent",
                    new HttpEntity<>(objectMapper.writeValueAsString(body), headers), String.class);

            return extractText(response);
        } catch (Exception ex) {
            // Timeout, 429 sin cuota, 5xx, respuesta inesperada: la IA nunca rompe el pedido
            log.warn("Falló la llamada a Gemini: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    // Gemini usa los roles "user" y "model"; el primer mensaje tiene que ser del usuario
    private List<Map<String, Object>> toContents(List<ChatMessage> messages) {
        List<Map<String, Object>> contents = new ArrayList<>();
        for (ChatMessage message : messages) {
            boolean fromUser = ChatMessage.ROLE_USER.equals(message.getRole());
            if (contents.isEmpty() && !fromUser) {
                continue;
            }
            contents.add(Map.of(
                    "role", fromUser ? "user" : "model",
                    "parts", List.of(Map.of("text", message.getText()))));
        }
        return contents;
    }

    // El texto generado está en candidates[0].content.parts[0].text
    @SuppressWarnings("unchecked")
    private Optional<String> extractText(String response) {
        Map<String, Object> root = objectMapper.readValue(response, Map.class);
        List<Map<String, Object>> candidates = (List<Map<String, Object>>) root.get("candidates");
        if (candidates == null || candidates.isEmpty()) {
            log.warn("Gemini no devolvió candidatos (posible bloqueo por seguridad)");
            return Optional.empty();
        }
        Map<String, Object> content = (Map<String, Object>) candidates.get(0).get("content");
        if (content == null) {
            return Optional.empty();
        }
        List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");
        if (parts == null || parts.isEmpty() || !(parts.get(0).get("text") instanceof String text)) {
            return Optional.empty();
        }
        return Optional.of(text);
    }
}
