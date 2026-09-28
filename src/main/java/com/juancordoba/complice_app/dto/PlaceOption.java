package com.juancordoba.complice_app.dto;

import com.juancordoba.complice_app.entity.PreferenceCategory;
import com.juancordoba.complice_app.entity.Taste;

// Opción de lugar para una cita; no se persiste hasta que la pareja la elige
public class PlaceOption {

    private String placeId;
    private String placeName;
    private String placeAddress;
    private PreferenceCategory category;
    // Gusto que matcheó el lugar (ej: PIZZA), para mostrarlo en la tarjeta
    private Taste taste;
    private Integer distanceMeters;

    public PlaceOption(String placeId, String placeName, String placeAddress,
                       Taste taste, Integer distanceMeters) {
        this.placeId = placeId;
        this.placeName = placeName;
        this.placeAddress = placeAddress;
        this.category = taste.getCategory();
        this.taste = taste;
        this.distanceMeters = distanceMeters;
    }

    public String getPlaceId() { return placeId; }
    public String getPlaceName() { return placeName; }
    public String getPlaceAddress() { return placeAddress; }
    public PreferenceCategory getCategory() { return category; }
    public Taste getTaste() { return taste; }
    public Integer getDistanceMeters() { return distanceMeters; }
}
