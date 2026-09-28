package com.juancordoba.complice_app.service;

import com.juancordoba.complice_app.dto.ChatMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Proveedor Gemini (generateContent), pidiendo la respuesta en JSON con schema
@Component
public class GeminiAiClient extends AbstractAiClient {

    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/";

    @Value("${gemini.api.key}")
    private String apiKey;

    @Value("${gemini.model}")
    private String model;

    @Value("${gemini.fallback-models:}")
    private List<String> fallbackModels;

    public GeminiAiClient(ObjectMapper objectMapper) {
        super(objectMapper);
    }

    @Override
    protected String providerName() { return "gemini"; }

    @Override
    protected String apiKey() { return apiKey; }

    @Override
    protected String mainModel() { return model; }

    @Override
    protected List<String> fallbackModels() { return fallbackModels; }

    @Override
    protected String url(String model) {
        return BASE_URL + model + ":generateContent";
    }

    @Override
    protected void addAuthentication(HttpHeaders headers, String apiKey) {
        headers.set("x-goog-api-key", apiKey);
    }

    @Override
    protected Map<String, Object> buildBody(String model, String systemPrompt, List<ChatMessage> messages,
                                            Map<String, Object> schema) {
        return Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", systemPrompt))),
                "contents", toContents(messages),
                "generationConfig", Map.of(
                        "responseMimeType", "application/json",
                        "responseSchema", toGeminiSchema(schema)));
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

    // El schema llega en JSON Schema estándar; responseSchema de Gemini usa tipos en mayúscula
    // y no acepta additionalProperties
    @SuppressWarnings("unchecked")
    private Object toGeminiSchema(Object node) {
        if (node instanceof Map<?, ?> map) {
            Map<String, Object> converted = new LinkedHashMap<>();
            for (Map.Entry<String, Object> entry : ((Map<String, Object>) map).entrySet()) {
                String key = entry.getKey();
                if ("additionalProperties".equals(key)) {
                    continue;
                }
                if ("type".equals(key) && entry.getValue() instanceof String type) {
                    converted.put(key, type.toUpperCase());
                } else if ("properties".equals(key) && entry.getValue() instanceof Map<?, ?> properties) {
                    Map<String, Object> convertedProperties = new LinkedHashMap<>();
                    for (Map.Entry<String, Object> property : ((Map<String, Object>) properties).entrySet()) {
                        convertedProperties.put(property.getKey(), toGeminiSchema(property.getValue()));
                    }
                    converted.put(key, convertedProperties);
                } else if ("items".equals(key)) {
                    converted.put(key, toGeminiSchema(entry.getValue()));
                } else {
                    converted.put(key, entry.getValue());
                }
            }
            return converted;
        }
        return node;
    }

    // El texto generado está en candidates[0].content.parts[0].text
    @Override
    @SuppressWarnings("unchecked")
    protected Optional<String> extractText(String response) {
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
