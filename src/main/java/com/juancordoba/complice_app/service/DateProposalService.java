package com.juancordoba.complice_app.service;

import com.juancordoba.complice_app.dto.OptionCategory;
import com.juancordoba.complice_app.dto.PlaceOption;
import com.juancordoba.complice_app.dto.SelectProposalRequest;
import com.juancordoba.complice_app.dto.geoapify.GeoapifyFeature;
import com.juancordoba.complice_app.dto.geoapify.GeoapifyProperties;
import com.juancordoba.complice_app.dto.geoapify.GeoapifyResponse;
import com.juancordoba.complice_app.entity.Couple;
import com.juancordoba.complice_app.entity.DateProposal;
import com.juancordoba.complice_app.entity.PreferenceCategory;
import com.juancordoba.complice_app.entity.Taste;
import com.juancordoba.complice_app.exception.InvalidProposalException;
import com.juancordoba.complice_app.exception.MissingPreferencesException;
import com.juancordoba.complice_app.exception.PlacesSearchException;
import com.juancordoba.complice_app.exception.ProposalAlreadyExistsException;
import com.juancordoba.complice_app.exception.ProposalNotFoundException;
import com.juancordoba.complice_app.exception.ProposalNotOwnedException;
import com.juancordoba.complice_app.repository.DateProposalRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class DateProposalService {

    // Cantidad de opciones por pedido: NEAR_OPTIONS del grupo cercano y el resto del lejano
    private static final int OPTIONS_COUNT = 3;
    private static final int NEAR_OPTIONS = 2;

    public static final int MIN_RADIUS_KM = 1;
    public static final int MAX_RADIUS_KM = 50;
    // Hasta este radio se ordena por cercanía; más allá no, para que no vengan solo lugares del centro
    private static final int PROXIMITY_BIAS_MAX_KM = 10;
    private static final int SEARCH_LIMIT = 60;
    private static final int WIDE_SEARCH_LIMIT = 100;
    private static final double EARTH_RADIUS_METERS = 6_371_000;

    private final DateProposalRepository dateProposalRepository;
    private final CoupleService coupleService;
    private final PreferenceService preferenceService;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${geoapify.api.key}")
    private String apiKey;

    public DateProposalService(DateProposalRepository dateProposalRepository,
                               CoupleService coupleService,
                               PreferenceService preferenceService,
                               ObjectMapper objectMapper) {
        this.dateProposalRepository = dateProposalRepository;
        this.coupleService = coupleService;
        this.preferenceService = preferenceService;
        this.restTemplate = new RestTemplate();
        this.objectMapper = objectMapper;
    }

    // Gustos a buscar cuando se elige una categoría: los afinados por el usuario o, si no eligió, todos los de la categoría
    private Set<Taste> tastesForCategory(PreferenceCategory category, Collection<String> tasteNames) {
        Set<Taste> tastes = EnumSet.noneOf(Taste.class);
        if (tasteNames == null || tasteNames.isEmpty()) {
            for (Taste taste : Taste.values()) {
                if (taste.getCategory() == category) {
                    tastes.add(taste);
                }
            }
            return tastes;
        }

        for (String name : tasteNames) {
            Taste taste = Taste.fromName(name);
            if (taste == null) {
                throw new InvalidProposalException("El gusto " + name + " no existe");
            }
            if (taste.getCategory() != category) {
                throw new InvalidProposalException("El gusto " + name + " no pertenece a la categoría " + category);
            }
            tastes.add(taste);
        }
        return tastes;
    }

    // Sorpréndanos: gustos en común de la pareja; si no hay (o no entran en el presupuesto), los de cualquiera de los dos
    private Set<Taste> tastesForSurprise(Couple couple, String budget) {
        Set<Taste> tastes1 = preferenceService.getTastes(couple.getUser1Id());
        Set<Taste> tastes2 = preferenceService.getTastes(couple.getUser2Id());

        Set<Taste> union = EnumSet.noneOf(Taste.class);
        union.addAll(tastes1);
        union.addAll(tastes2);
        if (union.isEmpty()) {
            throw new MissingPreferencesException("Ninguno de los dos cargó sus gustos todavía");
        }

        Set<Taste> common = EnumSet.noneOf(Taste.class);
        common.addAll(tastes1);
        common.retainAll(tastes2);

        Set<Taste> commonInBudget = filterByBudget(common, budget);
        return commonInBudget.isEmpty() ? filterByBudget(union, budget) : commonInBudget;
    }

    private Set<Taste> filterByBudget(Set<Taste> tastes, String budget) {
        Set<Taste> filtered = EnumSet.noneOf(Taste.class);
        for (Taste taste : tastes) {
            if (taste.fitsBudget(budget)) {
                filtered.add(taste);
            }
        }
        return filtered;
    }

    // Busca lugares de los gustos en Geoapify dentro del radio
    private List<PlaceOption> searchPlaces(Set<Taste> tastes, String budget, int radiusKm, double lat, double lng) {
        Set<String> geoapifyCategories = new LinkedHashSet<>();
        for (Taste taste : tastes) {
            geoapifyCategories.addAll(taste.getGeoapifyCategories());
        }

        int radiusMeters = radiusKm * 1000;
        boolean proximityBias = radiusKm <= PROXIMITY_BIAS_MAX_KM;
        String url = "https://api.geoapify.com/v2/places?categories=" + String.join(",", geoapifyCategories)
                + "&filter=circle:" + lng + "," + lat + "," + radiusMeters
                + "&limit=" + (proximityBias ? SEARCH_LIMIT : WIDE_SEARCH_LIMIT)
                + "&apiKey=" + apiKey;
        if (proximityBias) {
            url += "&bias=proximity:" + lng + "," + lat;
        }
        // Económico: se descartan los lugares marcados con entrada paga (los que no tienen dato quedan)
        if ("LOW".equals(budget)) {
            url += "&conditions=no_fee";
        }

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
            Taste taste = matchTaste(tastes, properties.getCategories());
            if (taste == null) {
                continue;
            }
            Integer distance = distanceMeters(lat, lng, properties);
            if (distance != null && distance > radiusMeters) {
                continue;
            }
            String address = isBlank(properties.getFormatted()) ? "Sin dirección" : properties.getFormatted();
            places.add(new PlaceOption(properties.getPlaceId(), properties.getName(), address, taste, distance));
        }

        places.sort(Comparator.comparing(PlaceOption::getDistanceMeters, Comparator.nullsLast(Comparator.naturalOrder())));
        return places;
    }

    // Gusto que corresponde al lugar: el de la categoría de Geoapify más específica (ej: una heladería
    // está en catering.cafe y en catering.cafe.ice_cream, gana ICE_CREAM sobre CAFE)
    private Taste matchTaste(Set<Taste> tastes, List<String> placeCategories) {
        if (placeCategories == null) {
            return null;
        }
        Taste best = null;
        int bestLength = -1;
        for (Taste taste : tastes) {
            for (String key : taste.getGeoapifyCategories()) {
                if (placeCategories.contains(key) && key.length() > bestLength) {
                    best = taste;
                    bestLength = key.length();
                }
            }
        }
        return best;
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

    // Distancia en línea recta (haversine) desde la ubicación del usuario; si no hay coordenadas, la de Geoapify
    private Integer distanceMeters(double lat, double lng, GeoapifyProperties properties) {
        if (properties.getLat() == null || properties.getLon() == null) {
            return properties.getDistance();
        }
        double dLat = Math.toRadians(properties.getLat() - lat);
        double dLng = Math.toRadians(properties.getLon() - lng);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(properties.getLat()))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return (int) Math.round(EARTH_RADIUS_METERS * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)));
    }

    private void moveUpTo(List<PlaceOption> source, List<PlaceOption> target, int count) {
        for (int i = 0; i < count && !source.isEmpty(); i++) {
            target.add(source.remove(0));
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    // Opciones de lugares según los filtros elegidos en el momento; no se guardan hasta que la pareja elige una
    public List<PlaceOption> getOptions(Long userId, double lat, double lng, OptionCategory optionCategory,
                                        Collection<String> tasteNames, int radiusKm, String budget,
                                        Collection<String> excludedPlaceIds) {
        Couple couple = coupleService.getActiveCouple(userId);

        if (!Taste.isValidBudget(budget)) {
            throw new InvalidProposalException("El presupuesto debe ser LOW, MEDIUM o HIGH");
        }
        if (radiusKm < MIN_RADIUS_KM || radiusKm > MAX_RADIUS_KM) {
            throw new InvalidProposalException("La distancia debe estar entre " + MIN_RADIUS_KM + " y " + MAX_RADIUS_KM + " km");
        }

        Set<Taste> tastes = switch (optionCategory) {
            case FOOD -> filterByBudget(tastesForCategory(PreferenceCategory.FOOD, tasteNames), budget);
            case OUTDOOR -> filterByBudget(tastesForCategory(PreferenceCategory.OUTDOOR, tasteNames), budget);
            case CULTURE -> filterByBudget(tastesForCategory(PreferenceCategory.CULTURE, tasteNames), budget);
            case SURPRISE -> tastesForSurprise(couple, budget);
        };
        if (tastes.isEmpty()) {
            throw new InvalidProposalException("Con ese presupuesto no hay planes de lo que eligieron. Probá subir el presupuesto.");
        }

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

        List<PlaceOption> candidates = searchPlaces(tastes, budget, radiusKm, lat, lng).stream()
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
