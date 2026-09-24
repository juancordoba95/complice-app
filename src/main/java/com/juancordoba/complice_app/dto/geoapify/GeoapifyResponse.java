package com.juancordoba.complice_app.dto.geoapify;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class GeoapifyResponse {

    private List<GeoapifyFeature> features;

    public List<GeoapifyFeature> getFeatures() { return features; }
    public void setFeatures(List<GeoapifyFeature> features) { this.features = features; }
}