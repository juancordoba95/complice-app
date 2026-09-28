package com.juancordoba.complice_app.entity;

import java.util.List;

// Gustos que un usuario puede elegir, mapeados a categorías de Geoapify.
// minBudget: presupuesto mínimo con el que se ofrece (Geoapify no tiene precios, es una aproximación por tipo de lugar).
public enum Taste {

    // Comida
    CAFE(PreferenceCategory.FOOD, "LOW", "catering.cafe"),
    ICE_CREAM(PreferenceCategory.FOOD, "LOW", "catering.ice_cream", "catering.cafe.ice_cream"),
    DESSERT(PreferenceCategory.FOOD, "LOW", "catering.cafe.dessert", "catering.cafe.cake", "catering.cafe.waffle",
            "catering.cafe.crepe", "catering.cafe.donut"),
    BURGER(PreferenceCategory.FOOD, "LOW", "catering.restaurant.burger", "catering.fast_food.burger"),
    PIZZA(PreferenceCategory.FOOD, "LOW", "catering.restaurant.pizza", "catering.fast_food.pizza"),
    GRILL(PreferenceCategory.FOOD, "MEDIUM", "catering.restaurant.steak_house", "catering.restaurant.argentinian"),
    ITALIAN(PreferenceCategory.FOOD, "MEDIUM", "catering.restaurant.italian"),
    MEXICAN(PreferenceCategory.FOOD, "MEDIUM", "catering.restaurant.mexican", "catering.restaurant.tacos"),
    BAR(PreferenceCategory.FOOD, "MEDIUM", "catering.bar", "catering.pub"),
    BREWERY(PreferenceCategory.FOOD, "MEDIUM", "catering.taproom", "catering.biergarten"),
    SUSHI(PreferenceCategory.FOOD, "HIGH", "catering.restaurant.sushi", "catering.restaurant.japanese"),

    // Aire libre (Geoapify no tiene categoría de plaza ni costanera; las plazas suelen estar cargadas como parque)
    PARK(PreferenceCategory.OUTDOOR, "LOW", "leisure.park"),
    GARDEN(PreferenceCategory.OUTDOOR, "LOW", "leisure.park.garden"),
    NATURE_RESERVE(PreferenceCategory.OUTDOOR, "LOW", "leisure.park.nature_reserve"),
    VIEWPOINT(PreferenceCategory.OUTDOOR, "LOW", "tourism.attraction.viewpoint"),
    BEACH(PreferenceCategory.OUTDOOR, "LOW", "beach"),
    PICNIC(PreferenceCategory.OUTDOOR, "LOW", "leisure.picnic"),
    ZOO(PreferenceCategory.OUTDOOR, "HIGH", "entertainment.zoo"),
    THEME_PARK(PreferenceCategory.OUTDOOR, "HIGH", "entertainment.theme_park"),

    // Cultura
    MUSEUM(PreferenceCategory.CULTURE, "LOW", "entertainment.museum"),
    GALLERY(PreferenceCategory.CULTURE, "LOW", "entertainment.culture.gallery"),
    ARTS_CENTRE(PreferenceCategory.CULTURE, "LOW", "entertainment.culture.arts_centre"),
    SIGHTS(PreferenceCategory.CULTURE, "LOW", "tourism.sights"),
    CINEMA(PreferenceCategory.CULTURE, "MEDIUM", "entertainment.cinema"),
    PLANETARIUM(PreferenceCategory.CULTURE, "MEDIUM", "entertainment.planetarium"),
    THEATRE(PreferenceCategory.CULTURE, "HIGH", "entertainment.culture.theatre"),
    AQUARIUM(PreferenceCategory.CULTURE, "HIGH", "entertainment.aquarium");

    private static final List<String> BUDGET_ORDER = List.of("LOW", "MEDIUM", "HIGH");

    private final PreferenceCategory category;
    private final String minBudget;
    private final List<String> geoapifyCategories;

    Taste(PreferenceCategory category, String minBudget, String... geoapifyCategories) {
        this.category = category;
        this.minBudget = minBudget;
        this.geoapifyCategories = List.of(geoapifyCategories);
    }

    public PreferenceCategory getCategory() { return category; }
    public String getMinBudget() { return minBudget; }
    public List<String> getGeoapifyCategories() { return geoapifyCategories; }

    // true si el gusto entra en el presupuesto (LOW < MEDIUM < HIGH)
    public boolean fitsBudget(String budget) {
        return BUDGET_ORDER.indexOf(minBudget) <= BUDGET_ORDER.indexOf(budget);
    }

    public static boolean isValidBudget(String budget) {
        return BUDGET_ORDER.contains(budget);
    }

    // Convierte un nombre (ej: "PIZZA") en Taste, o null si no existe
    public static Taste fromName(String name) {
        for (Taste taste : values()) {
            if (taste.name().equals(name)) {
                return taste;
            }
        }
        return null;
    }
}
