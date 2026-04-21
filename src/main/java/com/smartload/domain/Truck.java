package com.smartload.domain;

public record Truck(String id, int maxWeightLbs, int maxVolumeCuft) {
    public Truck {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("truck id is required");
        }
        if (maxWeightLbs <= 0) {
            throw new IllegalArgumentException("truck max_weight_lbs must be positive");
        }
        if (maxVolumeCuft <= 0) {
            throw new IllegalArgumentException("truck max_volume_cuft must be positive");
        }
    }
}
