package com.juancordoba.complice_app.dto.geoapify;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class GeoapifyFeature {

    private GeoapifyProperties properties;

    public GeoapifyProperties getProperties() { return properties; }
    public void setProperties(GeoapifyProperties properties) { this.properties = properties; }
}