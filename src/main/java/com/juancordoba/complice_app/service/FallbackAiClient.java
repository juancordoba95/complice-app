package com.juancordoba.complice_app.service;

import com.juancordoba.complice_app.dto.ChatMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// AiClient que se inyecta por defecto: usa el proveedor principal (ai.provider) y, si falla, el otro de respaldo
@Primary
@Component
public class FallbackAiClient implements AiClient {

    private static final Logger log = LoggerFactory.getLogger(FallbackAiClient.class);

    // El principal tiene como mucho este tiempo; el resto queda para el respaldo
    private static final Duration PRIMARY_MAX_TIME = Duration.ofSeconds(6);

    private final AiClient primary;
    private final AiClient backup;
    private final String primaryName;

    public FallbackAiClient(GroqAiClient groq, GeminiAiClient gemini, @Value("${ai.provider:groq}") String provider) {
        boolean geminiFirst = "gemini".equalsIgnoreCase(provider.trim());
        this.primary = geminiFirst ? gemini : groq;
        this.backup = geminiFirst ? groq : gemini;
        this.primaryName = geminiFirst ? "gemini" : "groq";
        if (!geminiFirst && !"groq".equalsIgnoreCase(provider.trim())) {
            log.warn("ai.provider={} no es válido (groq o gemini): se usa groq", provider);
        }
    }

    @Override
    public Optional<String> generateJson(String systemPrompt, List<ChatMessage> messages, Map<String, Object> schema,
                                         Duration maxTime) {
        long deadline = System.nanoTime() + maxTime.toNanos();

        Duration primaryTime = maxTime.compareTo(PRIMARY_MAX_TIME) < 0 ? maxTime : PRIMARY_MAX_TIME;
        Optional<String> result = primary.generateJson(systemPrompt, messages, schema, primaryTime);
        if (result.isPresent()) {
            return result;
        }

        Duration remaining = Duration.ofNanos(deadline - System.nanoTime());
        log.warn("IA: el proveedor principal ({}) falló, se prueba el respaldo con {} ms", primaryName, remaining.toMillis());
        return backup.generateJson(systemPrompt, messages, schema, remaining);
    }
}
