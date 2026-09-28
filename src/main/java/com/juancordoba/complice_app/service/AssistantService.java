package com.juancordoba.complice_app.service;

import com.juancordoba.complice_app.dto.AssistantSearch;
import com.juancordoba.complice_app.dto.ChatMessage;
import com.juancordoba.complice_app.dto.ChatRequest;
import com.juancordoba.complice_app.dto.ChatResponse;
import com.juancordoba.complice_app.dto.OptionCategory;
import com.juancordoba.complice_app.dto.PlaceOption;
import com.juancordoba.complice_app.entity.Couple;
import com.juancordoba.complice_app.entity.PreferenceCategory;
import com.juancordoba.complice_app.entity.Taste;
import com.juancordoba.complice_app.exception.InvalidChatRequestException;
import com.juancordoba.complice_app.exception.InvalidProposalException;
import com.juancordoba.complice_app.exception.MissingPreferencesException;
import com.juancordoba.complice_app.exception.PlacesSearchException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// Asistente de citas por chat: la IA interpreta el pedido y propone filtros; los lugares salen de Geoapify
@Service
public class AssistantService {

    private static final int MAX_MESSAGES = 10;
    private static final int MAX_MESSAGE_LENGTH = 500;
    private static final int DEFAULT_DISTANCE_KM = 5;
    private static final String DEFAULT_BUDGET = "MEDIUM";

    private static final String FALLBACK_REPLY = "Uy, ahora no puedo pensar planes 😅. Mientras tanto, "
            + "podés elegir los filtros vos en la pantalla de pedir cita.";

    private final AiClient aiClient;
    private final CoupleService coupleService;
    private final PreferenceService preferenceService;
    private final DateProposalService dateProposalService;
    private final ObjectMapper objectMapper;

    public AssistantService(AiClient aiClient, CoupleService coupleService, PreferenceService preferenceService,
                            DateProposalService dateProposalService, ObjectMapper objectMapper) {
        this.aiClient = aiClient;
        this.coupleService = coupleService;
        this.preferenceService = preferenceService;
        this.dateProposalService = dateProposalService;
        this.objectMapper = objectMapper;
    }

    public ChatResponse chat(Long userId, ChatRequest request) {
        List<ChatMessage> messages = validateMessages(request.getMessages());
        Couple couple = coupleService.getActiveCouple(userId);

        String systemPrompt = buildSystemPrompt(couple);
        Optional<String> aiJson = aiClient.generateJson(systemPrompt, messages, responseSchema());
        if (aiJson.isEmpty()) {
            return fallback();
        }

        Map<String, Object> parsed;
        try {
            parsed = objectMapper.readValue(aiJson.get(), Map.class);
        } catch (Exception ex) {
            return fallback();
        }
        if (!(parsed.get("reply") instanceof String reply) || reply.isBlank()) {
            return fallback();
        }

        AssistantSearch search = validateSearch(parsed.get("search"));
        if (search == null) {
            return new ChatResponse(reply, null, List.of(), true);
        }

        if (request.getLat() == null || request.getLng() == null) {
            return new ChatResponse(reply + "\n\nPara buscar lugares necesito tu ubicación: habilitala en el navegador.",
                    search, List.of(), true);
        }

        // Se reutiliza la misma lógica que la pantalla de pedir cita (3 lugares reales de Geoapify)
        try {
            List<PlaceOption> options = dateProposalService.getOptions(userId, request.getLat(), request.getLng(),
                    search.getCategory(), search.getTags().stream().map(Taste::name).toList(),
                    search.getDistanceKm(), search.getBudget(), null);
            if (options.isEmpty()) {
                reply += "\n\nNo encontré lugares con esos filtros. Probá con más distancia o más presupuesto.";
            }
            return new ChatResponse(reply, search, options, true);
        } catch (MissingPreferencesException | InvalidProposalException | PlacesSearchException ex) {
            return new ChatResponse(reply + "\n\n" + ex.getMessage(), search, List.of(), true);
        }
    }

    private ChatResponse fallback() {
        return new ChatResponse(FALLBACK_REPLY, null, List.of(), false);
    }

    // Últimos MAX_MESSAGES mensajes, cada uno recortado a MAX_MESSAGE_LENGTH caracteres
    private List<ChatMessage> validateMessages(List<ChatMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            throw new InvalidChatRequestException("Falta al menos un mensaje");
        }

        List<ChatMessage> recent = messages.subList(Math.max(0, messages.size() - MAX_MESSAGES), messages.size());
        List<ChatMessage> valid = new ArrayList<>();
        for (ChatMessage message : recent) {
            if (message == null || !(ChatMessage.ROLE_USER.equals(message.getRole())
                    || ChatMessage.ROLE_ASSISTANT.equals(message.getRole()))) {
                throw new InvalidChatRequestException("El role de cada mensaje debe ser user o assistant");
            }
            if (message.getText() == null || message.getText().isBlank()) {
                throw new InvalidChatRequestException("Los mensajes no pueden estar vacíos");
            }
            String text = message.getText().strip();
            valid.add(new ChatMessage(message.getRole(),
                    text.length() > MAX_MESSAGE_LENGTH ? text.substring(0, MAX_MESSAGE_LENGTH) : text));
        }

        if (!ChatMessage.ROLE_USER.equals(valid.get(valid.size() - 1).getRole())) {
            throw new InvalidChatRequestException("El último mensaje tiene que ser del usuario");
        }
        return valid;
    }

    // Categoría inválida = se descarta la búsqueda; tags, distancia o presupuesto inválidos = se corrigen
    @SuppressWarnings("unchecked")
    private AssistantSearch validateSearch(Object rawSearch) {
        if (!(rawSearch instanceof Map<?, ?> map)) {
            return null;
        }
        Map<String, Object> search = (Map<String, Object>) map;

        OptionCategory category = Arrays.stream(OptionCategory.values())
                .filter(c -> c.name().equals(search.get("category")))
                .findFirst()
                .orElse(null);
        if (category == null) {
            return null;
        }

        List<Taste> tags = new ArrayList<>();
        if (category != OptionCategory.SURPRISE && search.get("tags") instanceof List<?> rawTags) {
            PreferenceCategory preferenceCategory = PreferenceCategory.valueOf(category.name());
            for (Object rawTag : rawTags) {
                Taste taste = rawTag instanceof String name ? Taste.fromName(name) : null;
                if (taste != null && taste.getCategory() == preferenceCategory && !tags.contains(taste)) {
                    tags.add(taste);
                }
            }
        }

        int distanceKm = DEFAULT_DISTANCE_KM;
        if (search.get("distanceKm") instanceof Number number) {
            int km = (int) Math.round(number.doubleValue());
            if (km >= DateProposalService.MIN_RADIUS_KM && km <= DateProposalService.MAX_RADIUS_KM) {
                distanceKm = km;
            }
        }

        String budget = search.get("budget") instanceof String value && Taste.isValidBudget(value)
                ? value
                : DEFAULT_BUDGET;

        return new AssistantSearch(category, tags, distanceKm, budget);
    }

    // Prompt de sistema: solo gustos y catálogo válido; nunca nombres, emails ni IDs de los usuarios
    private String buildSystemPrompt(Couple couple) {
        Set<Taste> tastes1 = preferenceService.getTastes(couple.getUser1Id());
        Set<Taste> tastes2 = preferenceService.getTastes(couple.getUser2Id());

        Set<Taste> common = EnumSet.noneOf(Taste.class);
        common.addAll(tastes1);
        common.retainAll(tastes2);
        Set<Taste> only1 = EnumSet.noneOf(Taste.class);
        only1.addAll(tastes1);
        only1.removeAll(tastes2);
        Set<Taste> only2 = EnumSet.noneOf(Taste.class);
        only2.addAll(tastes2);
        only2.removeAll(tastes1);

        StringBuilder catalog = new StringBuilder();
        for (PreferenceCategory category : PreferenceCategory.values()) {
            catalog.append("- ").append(category.name()).append(": ");
            catalog.append(Arrays.stream(Taste.values())
                    .filter(t -> t.getCategory() == category)
                    .map(t -> t.name() + " (presupuesto mínimo " + t.getMinBudget() + ")")
                    .collect(Collectors.joining(", ")));
            catalog.append("\n");
        }

        return """
                Sos el asistente de citas de Cómplice, una app para parejas. Hablás en español rioplatense, \
                con tono cálido y breve (máximo 60 palabras por respuesta).

                Tu trabajo: entender qué plan tiene ganas de hacer la pareja y proponer filtros de búsqueda. \
                La app busca lugares reales con esos filtros y se los muestra como tarjetas.

                Reglas:
                - NUNCA nombres ni inventes lugares concretos (restaurantes, parques, museos, direcciones, precios, \
                horarios). Hablá del tipo de plan; los lugares los muestra la app.
                - Si el pedido es claro, completá "search" y en "reply" contá brevemente qué vas a buscar.
                - Si falta información importante, hacé UNA pregunta corta en "reply" y dejá "search" en null.
                - Si piden algo que no es una cita o salida, respondé amablemente que solo ayudás con planes \
                de citas y dejá "search" en null.
                - "category" SURPRISE usa los gustos de la pareja; con SURPRISE no hace falta "tags".
                - Usá solo valores del catálogo. "tags" son opcionales y tienen que ser de la categoría elegida.
                - "distanceKm" entre %d y %d (si no dicen nada, %d). Cerca = 1 a 3, en la ciudad = 5 a 15, \
                escapada = 20 a 50.
                - "budget": LOW (económico), MEDIUM (intermedio), HIGH (sin límite). Si no dicen nada, MEDIUM. \
                Un tag solo sirve si su presupuesto mínimo entra en el budget elegido.

                Catálogo (categoría: tags):
                %s
                Gustos de la pareja:
                - En común: %s
                - Solo de una persona: %s
                - Solo de la otra persona: %s
                """.formatted(DateProposalService.MIN_RADIUS_KM, DateProposalService.MAX_RADIUS_KM,
                DEFAULT_DISTANCE_KM, catalog, names(common), names(only1), names(only2));
    }

    private String names(Set<Taste> tastes) {
        return tastes.isEmpty() ? "ninguno" : tastes.stream().map(Taste::name).collect(Collectors.joining(", "));
    }

    // Schema de la respuesta de la IA: { reply, search } con search null o { category, tags, distanceKm, budget }
    private Map<String, Object> responseSchema() {
        List<String> categories = Arrays.stream(OptionCategory.values()).map(Enum::name).toList();
        List<String> tastes = Arrays.stream(Taste.values()).map(Enum::name).toList();

        Map<String, Object> search = Map.of(
                "type", "OBJECT",
                "nullable", true,
                "properties", Map.of(
                        "category", Map.of("type", "STRING", "enum", categories),
                        "tags", Map.of("type", "ARRAY", "items", Map.of("type", "STRING", "enum", tastes)),
                        "distanceKm", Map.of("type", "INTEGER"),
                        "budget", Map.of("type", "STRING", "enum", List.of("LOW", "MEDIUM", "HIGH"))),
                "required", List.of("category", "distanceKm", "budget"));

        return Map.of(
                "type", "OBJECT",
                "properties", Map.of(
                        "reply", Map.of("type", "STRING"),
                        "search", search),
                "required", List.of("reply", "search"));
    }
}
