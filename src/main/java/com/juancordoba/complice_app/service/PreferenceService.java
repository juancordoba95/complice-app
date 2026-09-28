package com.juancordoba.complice_app.service;

import com.juancordoba.complice_app.dto.PreferenceResponse;
import com.juancordoba.complice_app.entity.Preference;
import com.juancordoba.complice_app.entity.PreferenceCategory;
import com.juancordoba.complice_app.entity.Taste;
import com.juancordoba.complice_app.exception.InvalidPreferenceValueException;
import com.juancordoba.complice_app.repository.PreferenceRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class PreferenceService {

    private static final String SEPARATOR = ",";

    private final PreferenceRepository preferenceRepository;

    public PreferenceService(PreferenceRepository preferenceRepository) {
        this.preferenceRepository = preferenceRepository;
    }

    // Upsert de los gustos de una categoría; el value guarda los nombres separados por coma (ej: "CAFE,PIZZA").
    // Con la lista vacía se borra la fila: el usuario no tiene gustos en esa categoría.
    public PreferenceResponse savePreference(Long userId, String categoryName, List<String> tasteNames) {
        PreferenceCategory category = parseCategory(categoryName);
        List<Taste> tastes = validateTastes(category, tasteNames);

        if (tastes.isEmpty()) {
            preferenceRepository.findByUserIdAndCategory(userId, category).ifPresent(preferenceRepository::delete);
            return new PreferenceResponse(category, tastes);
        }

        Preference preference = preferenceRepository.findByUserIdAndCategory(userId, category)
                .orElseGet(() -> {
                    Preference p = new Preference();
                    p.setUserId(userId);
                    p.setCategory(category);
                    return p;
                });

        preference.setValue(String.join(SEPARATOR, tastes.stream().map(Taste::name).toList()));
        preferenceRepository.save(preference);
        return new PreferenceResponse(category, tastes);
    }

    public List<PreferenceResponse> getPreferences(Long userId) {
        return preferenceRepository.findByUserId(userId).stream()
                .map(p -> new PreferenceResponse(p.getCategory(), parseTastes(p)))
                .toList();
    }

    // Todos los gustos del usuario, de todas las categorías
    public Set<Taste> getTastes(Long userId) {
        Set<Taste> tastes = EnumSet.noneOf(Taste.class);
        for (Preference preference : preferenceRepository.findByUserId(userId)) {
            tastes.addAll(parseTastes(preference));
        }
        return tastes;
    }

    // Los nombres que ya no existen en Taste se ignoran
    private List<Taste> parseTastes(Preference preference) {
        List<Taste> tastes = new ArrayList<>();
        for (String name : preference.getValue().split(SEPARATOR)) {
            Taste taste = Taste.fromName(name.trim());
            if (taste != null && taste.getCategory() == preference.getCategory()) {
                tastes.add(taste);
            }
        }
        return tastes;
    }

    private PreferenceCategory parseCategory(String name) {
        for (PreferenceCategory category : PreferenceCategory.values()) {
            if (category.name().equals(name)) {
                return category;
            }
        }
        throw new InvalidPreferenceValueException("La categoría debe ser FOOD, OUTDOOR o CULTURE");
    }

    // Valida que cada gusto exista y sea de la categoría
    private List<Taste> validateTastes(PreferenceCategory category, List<String> tasteNames) {
        if (tasteNames == null) {
            throw new InvalidPreferenceValueException("Falta la lista de gustos (tastes)");
        }

        Set<Taste> tastes = new LinkedHashSet<>();
        for (String name : tasteNames) {
            Taste taste = Taste.fromName(name);
            if (taste == null) {
                throw new InvalidPreferenceValueException("El gusto " + name + " no existe");
            }
            if (taste.getCategory() != category) {
                throw new InvalidPreferenceValueException("El gusto " + name + " no pertenece a la categoría " + category);
            }
            tastes.add(taste);
        }
        return new ArrayList<>(tastes);
    }
}
