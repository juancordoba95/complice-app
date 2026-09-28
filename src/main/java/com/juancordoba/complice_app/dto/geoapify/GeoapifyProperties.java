package com.juancordoba.complice_app.dto.geoapify;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class GeoapifyProperties {

    private String name;
    private String formatted;

    @JsonProperty("place_id")
    private String placeId;

    // Distancia en metros al punto de "bias=proximity"
    private Integer distance;

    private Double lat;
    private Double lon;

    // Todas las categorías de Geoapify del lugar (ej: catering, catering.cafe, catering.cafe.ice_cream)
    private List<String> categories;

    public List<String> getCategories() { return categories; }
    public void setCategories(List<String> categories) { this.categories = categories; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getFormatted() { return formatted; }
    public void setFormatted(String formatted) { this.formatted = formatted; }

    public String getPlaceId() { return placeId; }
    public void setPlaceId(String placeId) { this.placeId = placeId; }

    public Integer getDistance() { return distance; }
    public void setDistance(Integer distance) { this.distance = distance; }

    public Double getLat() { return lat; }
    public void setLat(Double lat) { this.lat = lat; }

    public Double getLon() { return lon; }
    public void setLon(Double lon) { this.lon = lon; }
}
