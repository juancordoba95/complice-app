package com.juancordoba.complice_app.dto;

// Franja de distancia para buscar lugares, en metros
public enum DistanceRange {
    NEAR(0, 2000),
    CITY(0, 10000),
    GETAWAY(10000, 60000);

    private final int minMeters;
    private final int maxMeters;

    DistanceRange(int minMeters, int maxMeters) {
        this.minMeters = minMeters;
        this.maxMeters = maxMeters;
    }

    public int getMinMeters() { return minMeters; }
    public int getMaxMeters() { return maxMeters; }
}
