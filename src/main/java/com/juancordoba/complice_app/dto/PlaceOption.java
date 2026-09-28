package com.juancordoba.complice_app.dto;

import com.juancordoba.complice_app.entity.PreferenceCategory;

// Opción de lugar para una cita; no se persiste hasta que la pareja la elige
public class PlaceOption {

    private String placeId;
    private String placeName;
    private String placeAddress;
    private PreferenceCategory category;
    private Integer distanceMeters;

    public PlaceOption(String placeId, String placeName, String placeAddress,
                       PreferenceCategory category, Integer distanceMeters) {
        this.placeId = placeId;
        this.placeName = placeName;
        this.placeAddress = placeAddress;
        this.category = category;
        this.distanceMeters = distanceMeters;
    }

    public String getPlaceId() { return placeId; }
    public String getPlaceName() { return placeName; }
    public String getPlaceAddress() { return placeAddress; }
    public PreferenceCategory getCategory() { return category; }
    public Integer getDistanceMeters() { return distanceMeters; }
}
