package com.juancordoba.complice_app.dto;

import java.util.List;

// Gustos de una categoría (ej: FOOD -> [CAFE, PIZZA]); lista vacía = sin gustos en esa categoría
public class PreferenceRequest {

    // category y tastes van como texto para poder responder un 400 claro si algún valor no existe
    private String category;
    private List<String> tastes;

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public List<String> getTastes() { return tastes; }
    public void setTastes(List<String> tastes) { this.tastes = tastes; }
}
