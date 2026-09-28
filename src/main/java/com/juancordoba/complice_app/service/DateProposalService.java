package com.juancordoba.complice_app.service;

import com.juancordoba.complice_app.dto.geoapify.GeoapifyFeature;
import com.juancordoba.complice_app.dto.geoapify.GeoapifyProperties;
import com.juancordoba.complice_app.dto.geoapify.GeoapifyResponse;
import com.juancordoba.complice_app.entity.Couple;
import com.juancordoba.complice_app.entity.DateProposal;
import com.juancordoba.complice_app.entity.Preference;
import com.juancordoba.complice_app.entity.PreferenceCategory;
import com.juancordoba.complice_app.exception.MissingPreferencesException;
import com.juancordoba.complice_app.repository.DateProposalRepository;
import com.juancordoba.complice_app.repository.PreferenceRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class DateProposalService {

    private static final String DEFAULT_BUDGET = "MEDIUM";
    private static final String BUDGET_LOW = "LOW";
    private static final String BUDGET_MEDIUM = "MEDIUM";
    private static final String BUDGET_HIGH = "HIGH";

    private final DateProposalRepository dateProposalRepository;
    private final CoupleService coupleService;
    private final PreferenceRepository preferenceRepository;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${geoapify.api.key}")
    private String apiKey;

    public DateProposalService(DateProposalRepository dateProposalRepository,
                               CoupleService coupleService,
                               PreferenceRepository preferenceRepository,
                               ObjectMapper objectMapper) {
        this.dateProposalRepository = dateProposalRepository;
        this.coupleService = coupleService;
        this.preferenceRepository = preferenceRepository;
        this.restTemplate = new RestTemplate();
        this.objectMapper = objectMapper;
    }

    // Suma los values de FOOD, OUTDOOR y CULTURE y devuelve la categoría ganadora
    private PreferenceCategory determineWinningCategory(List<Preference> prefs1, List<Preference> prefs2) {
        int bestTotal = -1;
        PreferenceCategory winner = PreferenceCategory.FOOD;

        for (PreferenceCategory category : List.of(PreferenceCategory.FOOD, PreferenceCategory.OUTDOOR, PreferenceCategory.CULTURE)) {
            int total = preferenceValue(prefs1, category) + preferenceValue(prefs2, category);
            if (total > bestTotal) {
                bestTotal = total;
                winner = category;
            }
        }

        return winner;
    }

    // Devuelve el value de la categoría en la lista, o 0 si no existe
    private int preferenceValue(List<Preference> preferences, PreferenceCategory category) {
        return findByCategory(preferences, category)
                .map(p -> Integer.parseInt(p.getValue()))
                .orElse(0);
    }

    // Calcula el presupuesto más restrictivo entre ambos usuarios
    private String determineBudget(List<Preference> prefs1, List<Preference> prefs2) {
        String budget1 = findByCategory(prefs1, PreferenceCategory.BUDGET)
                .map(Preference::getValue)
                .orElse(DEFAULT_BUDGET);
        String budget2 = findByCategory(prefs2, PreferenceCategory.BUDGET)
                .map(Preference::getValue)
                .orElse(DEFAULT_BUDGET);

        if (BUDGET_LOW.equals(budget1) || BUDGET_LOW.equals(budget2)) {
            return BUDGET_LOW;
        }
        if (BUDGET_MEDIUM.equals(budget1) || BUDGET_MEDIUM.equals(budget2)) {
            return BUDGET_MEDIUM;
        }
        return BUDGET_HIGH;
    }

    // Busca un lugar en Geoapify cerca de la ubicación y devuelve {nombre, dirección}
    private String[] searchPlaceholderPlace(PreferenceCategory category, String budget, double lat, double lng) {
        try {
            String geoapifyCategory = switch (category) {
                case FOOD -> "catering.restaurant";
                case OUTDOOR -> "leisure.park";
                case CULTURE -> "entertainment.museum";
                default -> "catering.restaurant";
            };

            String url = "https://api.geoapify.com/v2/places?categories=" + geoapifyCategory
                    + "&filter=circle:" + lng + "," + lat + ",5000"
                    + "&bias=proximity:" + lng + "," + lat
                    + "&limit=1&apiKey=" + apiKey;

            String json = restTemplate.getForObject(url, String.class);

            GeoapifyResponse response = objectMapper.readValue(json, GeoapifyResponse.class);
            List<GeoapifyFeature> features = response.getFeatures();
            if (features == null || features.isEmpty()) {
                return new String[]{"No se encontraron lugares", "Sin dirección"};
            }

            GeoapifyProperties properties = features.get(0).getProperties();
            String name = properties != null && properties.getName() != null ? properties.getName() : "Lugar sin nombre";
            String formatted = properties != null && properties.getFormatted() != null ? properties.getFormatted() : "Sin dirección";

            return new String[]{name, formatted};
        } catch (Exception ex) {
            return new String[]{"Error al buscar lugares", "Sin dirección"};
        }
    }

    private java.util.Optional<Preference> findByCategory(List<Preference> preferences, PreferenceCategory category) {
        return preferences.stream()
                .filter(p -> p.getCategory() == category)
                .findFirst();
    }

    public DateProposal generateProposal(Long userId, double lat, double lng) {
        Couple couple = coupleService.getActiveCouple(userId);

        List<Preference> prefs1 = preferenceRepository.findByUserId(couple.getUser1Id());
        List<Preference> prefs2 = preferenceRepository.findByUserId(couple.getUser2Id());

        // Los dos integrantes tienen que haber cargado gustos antes de pedir una propuesta
        if (prefs1.isEmpty() || prefs2.isEmpty()) {
            throw new MissingPreferencesException("Los dos integrantes de la pareja tienen que cargar sus preferencias");
        }

        PreferenceCategory category = determineWinningCategory(prefs1, prefs2);
        String budget = determineBudget(prefs1, prefs2);
        String[] place = searchPlaceholderPlace(category, budget, lat, lng);

        DateProposal proposal = new DateProposal();
        proposal.setCoupleId(couple.getId());
        proposal.setCategory(category);
        proposal.setPlaceName(place[0]);
        proposal.setPlaceAddress(place[1]);
        proposal.setCreatedAt(LocalDateTime.now());

        return dateProposalRepository.save(proposal);
    }

    public List<DateProposal> getHistory(Long userId) {
        Couple couple = coupleService.getActiveCouple(userId);
        return dateProposalRepository.findByCoupleIdOrderByCreatedAtDesc(couple.getId());
    }
}