package com.juancordoba.complice_app.dto.geoapify;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class GeoapifyProperties {

    private String name;
    private String formatted;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getFormatted() { return formatted; }
    public void setFormatted(String formatted) { this.formatted = formatted; }
}