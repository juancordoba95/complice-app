package com.juancordoba.complice_app.service;

import com.juancordoba.complice_app.dto.ChatMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// Lógica común de los proveedores de IA por HTTP: reintento ante 503/429, modelos alternativos y tiempo máximo.
// Cada proveedor solo define URL, autenticación, body y cómo leer el texto de la respuesta.
public abstract class AbstractAiClient implements AiClient {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(4);
    private static final Duration RETRY_PAUSE = Duration.ofMillis(700);
    // Con menos tiempo que esto no vale la pena empezar otro intento
    private static final Duration MIN_ATTEMPT_TIME = Duration.ofSeconds(1);
    private static final int ATTEMPTS_PER_MODEL = 2;

    protected final ObjectMapper objectMapper;

    protected AbstractAiClient(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    // Nombre para los logs (ej: "groq")
    protected abstract String providerName();

    protected abstract String apiKey();

    protected abstract String mainModel();

    protected abstract List<String> fallbackModels();

    protected abstract String url(String model);

    protected abstract void addAuthentication(HttpHeaders headers, String apiKey);

    protected abstract Map<String, Object> buildBody(String model, String systemPrompt, List<ChatMessage> messages,
                                                     Map<String, Object> schema);

    // Texto generado dentro de la respuesta del proveedor, o vacío si no vino (ej: bloqueo por seguridad)
    protected abstract Optional<String> extractText(String response);

    @Override
    public Optional<String> generateJson(String systemPrompt, List<ChatMessage> messages, Map<String, Object> schema,
                                         Duration maxTime) {
        String key = apiKey();
        if (key == null || key.isBlank()) {
            log.warn("IA {}: no hay API key configurada, se omite", providerName());
            return Optional.empty();
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        addAuthentication(headers, key);

        long deadline = System.nanoTime() + maxTime.toNanos();

        for (String model : modelsToTry()) {
            for (int attempt = 1; attempt <= ATTEMPTS_PER_MODEL; attempt++) {
                Duration remaining = Duration.ofNanos(deadline - System.nanoTime());
                if (remaining.compareTo(MIN_ATTEMPT_TIME) < 0) {
                    log.warn("IA {}: se agotó el tiempo disponible ({} ms)", providerName(), maxTime.toMillis());
                    return Optional.empty();
                }

                try {
                    String body = objectMapper.writeValueAsString(buildBody(model, systemPrompt, messages, schema));
                    String response = post(url(model), new HttpEntity<>(body, headers), remaining);
                    Optional<String> text = extractText(response);
                    if (text.isPresent()) {
                        log.info("IA respondió: proveedor={} modelo={} (intento {})", providerName(), model, attempt);
                    } else {
                        log.warn("IA {} {}: respuesta sin texto", providerName(), model);
                    }
                    return text;
                } catch (HttpStatusCodeException ex) {
                    int status = ex.getStatusCode().value();
                    if (status == 503 || status == 429) {
                        // Alta demanda o sin cuota: una pausa y un reintento; si sigue, el próximo modelo
                        log.warn("IA {} {} respondió {} (intento {})", providerName(), model, status, attempt);
                        if (attempt < ATTEMPTS_PER_MODEL && !pause(deadline)) {
                            return Optional.empty();
                        }
                        continue;
                    }
                    if (status == 404) {
                        log.warn("IA {}: el modelo {} no está disponible (404), se prueba el siguiente", providerName(), model);
                        break;
                    }
                    // 400/401/403: el problema es el request o la key, otro modelo fallaría igual
                    log.warn("IA {} {} respondió {}: {}", providerName(), model, status, ex.getMessage());
                    return Optional.empty();
                } catch (ResourceAccessException ex) {
                    // Timeout o error de red: no se reintenta el mismo modelo, se prueba el siguiente
                    log.warn("IA {} {} no respondió a tiempo: {}", providerName(), model, ex.getMessage());
                    break;
                } catch (Exception ex) {
                    log.warn("IA {} {}: falló la llamada: {}", providerName(), model, ex.getMessage());
                    return Optional.empty();
                }
            }
        }

        log.warn("IA {}: ningún modelo pudo responder", providerName());
        return Optional.empty();
    }

    // Modelo principal primero y después los alternativos, sin repetidos ni vacíos
    private List<String> modelsToTry() {
        Set<String> models = new LinkedHashSet<>();
        models.add(mainModel().trim());
        List<String> fallbacks = fallbackModels();
        if (fallbacks != null) {
            for (String fallback : fallbacks) {
                if (fallback != null && !fallback.isBlank()) {
                    models.add(fallback.trim());
                }
            }
        }
        return new ArrayList<>(models);
    }

    // Los timeouts de cada intento se recortan al tiempo que queda, para no pasar maxTime
    private String post(String url, HttpEntity<String> request, Duration remaining) {
        Duration connectTimeout = min(CONNECT_TIMEOUT, remaining.dividedBy(2));
        Duration readTimeout = min(READ_TIMEOUT, remaining.minus(connectTimeout));

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeout);
        requestFactory.setReadTimeout(readTimeout);

        return new RestTemplate(requestFactory).postForObject(url, request, String.class);
    }

    // Devuelve false si no queda tiempo para pausar y reintentar
    private boolean pause(long deadline) {
        Duration remaining = Duration.ofNanos(deadline - System.nanoTime());
        if (remaining.compareTo(RETRY_PAUSE.plus(MIN_ATTEMPT_TIME)) < 0) {
            log.warn("IA {}: no queda tiempo para reintentar", providerName());
            return false;
        }
        try {
            Thread.sleep(RETRY_PAUSE.toMillis());
            return true;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private Duration min(Duration a, Duration b) {
        return a.compareTo(b) <= 0 ? a : b;
    }
}
