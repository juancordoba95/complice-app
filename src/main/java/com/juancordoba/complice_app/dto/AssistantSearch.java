package com.juancordoba.complice_app.dto;

import com.juancordoba.complice_app.entity.Taste;

import java.util.List;

// Filtros de búsqueda propuestos por la IA, ya validados
public class AssistantSearch {

    private OptionCategory category;
    private List<Taste> tags;
    private int distanceKm;
    private String budget;

    public AssistantSearch(OptionCategory category, List<Taste> tags, int distanceKm, String budget) {
        this.category = category;
        this.tags = tags;
        this.distanceKm = distanceKm;
        this.budget = budget;
    }

    public OptionCategory getCategory() { return category; }
    public List<Taste> getTags() { return tags; }
    public int getDistanceKm() { return distanceKm; }
    public String getBudget() { return budget; }
}
