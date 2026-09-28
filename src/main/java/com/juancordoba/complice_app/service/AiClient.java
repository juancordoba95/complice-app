package com.juancordoba.complice_app.service;

import com.juancordoba.complice_app.dto.ChatMessage;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Cliente de IA genérico. Nunca lanza excepciones: si la IA falla, tarda o no hay cuota, devuelve vacío.
public interface AiClient {

    // Devuelve el texto JSON generado según el schema (JSON Schema estándar), o vacío si no se pudo generar
    // dentro de maxTime (sumando reintentos y modelos alternativos)
    Optional<String> generateJson(String systemPrompt, List<ChatMessage> messages, Map<String, Object> schema,
                                  Duration maxTime);
}
