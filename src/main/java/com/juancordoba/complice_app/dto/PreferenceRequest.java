package com.juancordoba.complice_app.dto;

import com.juancordoba.complice_app.entity.PreferenceCategory;

public class PreferenceRequest {

    private PreferenceCategory category;
    private String value;

    public PreferenceCategory getCategory() { return category; }
    public void setCategory(PreferenceCategory category) { this.category = category; }

    public String getValue() { return value; }
    public void setValue(String value) { this.value = value; }
}