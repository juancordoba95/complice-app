package com.juancordoba.complice_app.service;

import com.juancordoba.complice_app.entity.Couple;
import com.juancordoba.complice_app.entity.DateProposal;
import com.juancordoba.complice_app.entity.Preference;
import com.juancordoba.complice_app.entity.PreferenceCategory;
import com.juancordoba.complice_app.exception.CoupleNotFoundException;
import com.juancordoba.complice_app.repository.CoupleRepository;
import com.juancordoba.complice_app.repository.DateProposalRepository;
import com.juancordoba.complice_app.repository.PreferenceRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class DateProposalService {

    private static final String DEFAULT_BUDGET = "MEDIUM";
    private static final String BUDGET_LOW = "LOW";
    private static final String BUDGET_MEDIUM = "MEDIUM";
    private static final String BUDGET_HIGH = "HIGH";

    private final DateProposalRepository dateProposalRepository;
    private final CoupleRepository coupleRepository;
    private final PreferenceRepository preferenceRepository;

    public DateProposalService(DateProposalRepository dateProposalRepository,
                               CoupleRepository coupleRepository,
                               PreferenceRepository preferenceRepository) {
        this.dateProposalRepository = dateProposalRepository;
        this.coupleRepository = coupleRepository;
        this.preferenceRepository = preferenceRepository;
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

    // Placeholder: se reemplazará por la llamada real a Google Places API
    private String[] searchPlaceholderPlace(PreferenceCategory category, String budget, double lat, double lng) {
        return new String[]{"Lugar de prueba", "Dirección de prueba 123"};
    }

    private java.util.Optional<Preference> findByCategory(List<Preference> preferences, PreferenceCategory category) {
        return preferences.stream()
                .filter(p -> p.getCategory() == category)
                .findFirst();
    }

    public DateProposal generateProposal(Long coupleId, double lat, double lng) {
        Couple couple = coupleRepository.findById(coupleId)
                .orElseThrow(() -> new CoupleNotFoundException("La pareja no existe"));

        List<Preference> prefs1 = preferenceRepository.findByUserId(couple.getUser1Id());
        List<Preference> prefs2 = couple.getUser2Id() != null
                ? preferenceRepository.findByUserId(couple.getUser2Id())
                : List.of();

        PreferenceCategory category = determineWinningCategory(prefs1, prefs2);
        String budget = determineBudget(prefs1, prefs2);
        String[] place = searchPlaceholderPlace(category, budget, lat, lng);

        DateProposal proposal = new DateProposal();
        proposal.setCoupleId(coupleId);
        proposal.setCategory(category);
        proposal.setPlaceName(place[0]);
        proposal.setPlaceAddress(place[1]);
        proposal.setCreatedAt(LocalDateTime.now());

        return dateProposalRepository.save(proposal);
    }

    public List<DateProposal> getHistory(Long coupleId) {
        return dateProposalRepository.findByCoupleIdOrderByCreatedAtDesc(coupleId);
    }
}