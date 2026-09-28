package com.juancordoba.complice_app.service;

import com.juancordoba.complice_app.dto.PlaceOption;
import com.juancordoba.complice_app.dto.SelectProposalRequest;
import com.juancordoba.complice_app.dto.geoapify.GeoapifyFeature;
import com.juancordoba.complice_app.dto.geoapify.GeoapifyProperties;
import com.juancordoba.complice_app.dto.geoapify.GeoapifyResponse;
import com.juancordoba.complice_app.entity.Couple;
import com.juancordoba.complice_app.entity.DateProposal;
import com.juancordoba.complice_app.entity.Preference;
import com.juancordoba.complice_app.entity.PreferenceCategory;
import com.juancordoba.complice_app.exception.InvalidProposalException;
import com.juancordoba.complice_app.exception.MissingPreferencesException;
import com.juancordoba.complice_app.exception.PlacesSearchException;
import com.juancordoba.complice_app.exception.ProposalAlreadyExistsException;
import com.juancordoba.complice_app.exception.ProposalNotFoundException;
import com.juancordoba.complice_app.exception.ProposalNotOwnedException;
import com.juancordoba.complice_app.repository.DateProposalRepository;
import com.juancordoba.complice_app.repository.PreferenceRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class DateProposalService {

    private static final String DEFAULT_BUDGET = "MEDIUM";
    private static final String BUDGET_LOW = "LOW";
    private static final String BUDGET_MEDIUM = "MEDIUM";
    private static final String BUDGET_HIGH = "HIGH";

    // Cantidad de opciones por pedido: NEAR_OPTIONS del grupo cercano y el resto del lejano
    private static final int OPTIONS_COUNT = 5;
    private static final int NEAR_OPTIONS = 3;
    private static final int SEARCH_RADIUS_METERS = 8000;
    private static final int SEARCH_LIMIT = 60;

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

    // Busca lugares de la categoría en Geoapify, ordenados por distancia a la ubicación
    private List<PlaceOption> searchPlaces(PreferenceCategory category, double lat, double lng) {
        String geoapifyCategory = switch (category) {
            case FOOD -> "catering.restaurant";
            case OUTDOOR -> "leisure.park";
            case CULTURE -> "entertainment.museum";
            default -> "catering.restaurant";
        };

        String url = "https://api.geoapify.com/v2/places?categories=" + geoapifyCategory
                + "&filter=circle:" + lng + "," + lat + "," + SEARCH_RADIUS_METERS
                + "&bias=proximity:" + lng + "," + lat
                + "&limit=" + SEARCH_LIMIT + "&apiKey=" + apiKey;

        GeoapifyResponse response;
        try {
            String json = restTemplate.getForObject(url, String.class);
            response = objectMapper.readValue(json, GeoapifyResponse.class);
        } catch (Exception ex) {
            throw new PlacesSearchException("No pudimos buscar lugares en este momento. Probá de nuevo en un rato.");
        }

        List<PlaceOption> places = new ArrayList<>();
        List<GeoapifyFeature> features = response.getFeatures();
        if (features == null) {
            return places;
        }

        for (GeoapifyFeature feature : features) {
            GeoapifyProperties properties = feature.getProperties();
            // Sin nombre o sin id no sirve como opción de cita
            if (properties == null || isBlank(properties.getName()) || isBlank(properties.getPlaceId())) {
                continue;
            }
            String address = isBlank(properties.getFormatted()) ? "Sin dirección" : properties.getFormatted();
            places.add(new PlaceOption(properties.getPlaceId(), properties.getName(), address,
                    category, properties.getDistance()));
        }

        places.sort(Comparator.comparing(PlaceOption::getDistanceMeters, Comparator.nullsLast(Comparator.naturalOrder())));
        return places;
    }

    // Mezcla lugares cerca y lejos: el tercio más cercano es "cerca", el resto "lejos"; se eligen al azar
    private List<PlaceOption> pickMixedOptions(List<PlaceOption> candidates) {
        int nearSize = Math.max(1, (int) Math.ceil(candidates.size() / 3.0));
        List<PlaceOption> near = new ArrayList<>(candidates.subList(0, Math.min(nearSize, candidates.size())));
        List<PlaceOption> far = new ArrayList<>(candidates.subList(near.size(), candidates.size()));
        Collections.shuffle(near);
        Collections.shuffle(far);

        List<PlaceOption> picked = new ArrayList<>();
        moveUpTo(near, picked, NEAR_OPTIONS);
        moveUpTo(far, picked, OPTIONS_COUNT - picked.size());
        // Si algún grupo no alcanzó, se completa con lo que quede del otro
        moveUpTo(near, picked, OPTIONS_COUNT - picked.size());

        picked.sort(Comparator.comparing(PlaceOption::getDistanceMeters, Comparator.nullsLast(Comparator.naturalOrder())));
        return picked;
    }

    private void moveUpTo(List<PlaceOption> source, List<PlaceOption> target, int count) {
        for (int i = 0; i < count && !source.isEmpty(); i++) {
            target.add(source.remove(0));
        }
    }

    private java.util.Optional<Preference> findByCategory(List<Preference> preferences, PreferenceCategory category) {
        return preferences.stream()
                .filter(p -> p.getCategory() == category)
                .findFirst();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    // Opciones de lugares para la pareja; no se guardan hasta que eligen una
    public List<PlaceOption> getOptions(Long userId, double lat, double lng, Collection<String> excludedPlaceIds) {
        Couple couple = coupleService.getActiveCouple(userId);

        List<Preference> prefs1 = preferenceRepository.findByUserId(couple.getUser1Id());
        List<Preference> prefs2 = preferenceRepository.findByUserId(couple.getUser2Id());

        // Los dos integrantes tienen que haber cargado gustos antes de pedir una propuesta
        if (prefs1.isEmpty() || prefs2.isEmpty()) {
            throw new MissingPreferencesException("Los dos integrantes de la pareja tienen que cargar sus preferencias");
        }

        PreferenceCategory category = determineWinningCategory(prefs1, prefs2);

        // Se excluyen los lugares ya mostrados y los que ya están en el historial
        Set<String> excluded = new HashSet<>();
        if (excludedPlaceIds != null) {
            excluded.addAll(excludedPlaceIds);
        }
        Set<String> historyKeys = new HashSet<>();
        for (DateProposal past : dateProposalRepository.findByCoupleIdOrderByCreatedAtDesc(couple.getId())) {
            if (past.getPlaceId() != null) {
                excluded.add(past.getPlaceId());
            }
            // Las propuestas viejas no tienen placeId: se comparan por nombre + dirección
            historyKeys.add(past.getPlaceName() + "|" + past.getPlaceAddress());
        }

        List<PlaceOption> candidates = searchPlaces(category, lat, lng).stream()
                .filter(place -> !excluded.contains(place.getPlaceId()))
                .filter(place -> !historyKeys.contains(place.getPlaceName() + "|" + place.getPlaceAddress()))
                .toList();

        return pickMixedOptions(candidates);
    }

    // Guarda en el historial el lugar que eligió la pareja
    public DateProposal selectProposal(Long userId, SelectProposalRequest request) {
        Couple couple = coupleService.getActiveCouple(userId);

        if (isBlank(request.getPlaceId()) || isBlank(request.getPlaceName())
                || isBlank(request.getPlaceAddress()) || request.getCategory() == null) {
            throw new InvalidProposalException("Faltan datos del lugar elegido (placeId, placeName, placeAddress y category)");
        }

        if (dateProposalRepository.existsByCoupleIdAndPlaceId(couple.getId(), request.getPlaceId())) {
            throw new ProposalAlreadyExistsException("Ese lugar ya está en el historial de la pareja");
        }

        DateProposal proposal = new DateProposal();
        proposal.setCoupleId(couple.getId());
        proposal.setPlaceId(request.getPlaceId());
        proposal.setCategory(request.getCategory());
        proposal.setPlaceName(request.getPlaceName());
        proposal.setPlaceAddress(request.getPlaceAddress());
        proposal.setCreatedAt(LocalDateTime.now());

        return dateProposalRepository.save(proposal);
    }

    public List<DateProposal> getHistory(Long userId) {
        Couple couple = coupleService.getActiveCouple(userId);
        return dateProposalRepository.findByCoupleIdOrderByCreatedAtDesc(couple.getId());
    }

    // Borra una propuesta solo si pertenece a la pareja activa del usuario
    public void deleteProposal(Long userId, Long proposalId) {
        Couple couple = coupleService.getActiveCouple(userId);

        DateProposal proposal = dateProposalRepository.findById(proposalId)
                .orElseThrow(() -> new ProposalNotFoundException("La propuesta no existe"));

        if (!proposal.getCoupleId().equals(couple.getId())) {
            throw new ProposalNotOwnedException("La propuesta no pertenece a tu pareja");
        }

        dateProposalRepository.delete(proposal);
    }
}
