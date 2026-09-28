package com.juancordoba.complice_app.dto;

import com.juancordoba.complice_app.entity.PreferenceCategory;

// Lugar elegido por la pareja entre las opciones de GET /proposals/options
public class SelectProposalRequest {

    private String placeId;
    private String placeName;
    private String placeAddress;
    private PreferenceCategory category;

    public String getPlaceId() { return placeId; }
    public void setPlaceId(String placeId) { this.placeId = placeId; }

    public String getPlaceName() { return placeName; }
    public void setPlaceName(String placeName) { this.placeName = placeName; }

    public String getPlaceAddress() { return placeAddress; }
    public void setPlaceAddress(String placeAddress) { this.placeAddress = placeAddress; }

    public PreferenceCategory getCategory() { return category; }
    public void setCategory(PreferenceCategory category) { this.category = category; }
}
