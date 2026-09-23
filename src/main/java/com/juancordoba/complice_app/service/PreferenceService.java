package com.juancordoba.complice_app.service;

import com.juancordoba.complice_app.entity.Preference;
import com.juancordoba.complice_app.entity.PreferenceCategory;
import com.juancordoba.complice_app.repository.PreferenceRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PreferenceService {

    private final PreferenceRepository preferenceRepository;

    public PreferenceService(PreferenceRepository preferenceRepository) {
        this.preferenceRepository = preferenceRepository;
    }

    // Upsert: si ya existe la categoría para ese usuario, actualiza el value
    public Preference savePreference(Long userId, PreferenceCategory category, String value) {
        Preference preference = preferenceRepository.findByUserIdAndCategory(userId, category)
                .orElseGet(() -> {
                    Preference p = new Preference();
                    p.setUserId(userId);
                    p.setCategory(category);
                    return p;
                });

        preference.setValue(value);
        return preferenceRepository.save(preference);
    }

    public List<Preference> getPreferences(Long userId) {
        return preferenceRepository.findByUserId(userId);
    }
}
