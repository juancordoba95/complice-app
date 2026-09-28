package com.juancordoba.complice_app.service;

import com.juancordoba.complice_app.dto.ChatMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Proveedor Groq (API compatible con OpenAI: /chat/completions), con salida JSON según schema
@Component
public class GroqAiClient extends AbstractAiClient {

    private static final String URL = "https://api.groq.com/openai/v1/chat/completions";
    // Según la documentación de Groq, strict (salida garantizada según el schema) solo lo soportan los gpt-oss
    private static final String STRICT_MODELS_PREFIX = "openai/gpt-oss";

    @Value("${groq.api.key}")
    private String apiKey;

    @Value("${groq.model}")
    private String model;

    @Value("${groq.fallback-models:}")
    private List<String> fallbackModels;

    public GroqAiClient(ObjectMapper objectMapper) {
        super(objectMapper);
    }

    @Override
    protected String providerName() { return "groq"; }

    @Override
    protected String apiKey() { return apiKey; }

    @Override
    protected String mainModel() { return model; }

    @Override
    protected List<String> fallbackModels() { return fallbackModels; }

    @Override
    protected String url(String model) {
        return URL;
    }

    @Override
    protected void addAuthentication(HttpHeaders headers, String apiKey) {
        headers.setBearerAuth(apiKey);
    }

    @Override
    protected Map<String, Object> buildBody(String model, String systemPrompt, List<ChatMessage> messages,
                                            Map<String, Object> schema) {
        List<Map<String, Object>> chat = new ArrayList<>();
        chat.add(Map.of("role", "system", "content", systemPrompt));
        for (ChatMessage message : messages) {
            chat.add(Map.of("role", message.getRole(), "content", message.getText()));
        }

        return Map.of(
                "model", model,
                "messages", chat,
                "response_format", Map.of(
                        "type", "json_schema",
                        "json_schema", Map.of(
                                "name", "assistant_reply",
                                "strict", model.startsWith(STRICT_MODELS_PREFIX),
                                "schema", schema)));
    }

    // El texto generado está en choices[0].message.content
    @Override
    @SuppressWarnings("unchecked")
    protected Optional<String> extractText(String response) {
        Map<String, Object> root = objectMapper.readValue(response, Map.class);
        List<Map<String, Object>> choices = (List<Map<String, Object>>) root.get("choices");
        if (choices == null || choices.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
        if (message == null || !(message.get("content") instanceof String content) || content.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(content);
    }
}
