package com.juancordoba.complice_app.dto;

import com.juancordoba.complice_app.entity.PreferenceCategory;
import com.juancordoba.complice_app.entity.Taste;

import java.util.List;

public class PreferenceResponse {

    private PreferenceCategory category;
    private List<Taste> tastes;

    public PreferenceResponse(PreferenceCategory category, List<Taste> tastes) {
        this.category = category;
        this.tastes = tastes;
    }

    public PreferenceCategory getCategory() { return category; }
    public List<Taste> getTastes() { return tastes; }
}
