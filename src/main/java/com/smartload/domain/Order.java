package com.smartload.domain;

import java.time.LocalDate;

public record Order(
        String id,
        long payoutCents,
        int weightLbs,
        int volumeCuft,
        String origin,
        String destination,
        LocalDate pickupDate,
        LocalDate deliveryDate,
        boolean isHazmat
) {
    public Order {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("order id is required");
        }
        if (payoutCents < 0) {
            throw new IllegalArgumentException("order " + id + " payout_cents must be >= 0");
        }
        if (weightLbs <= 0) {
            throw new IllegalArgumentException("order " + id + " weight_lbs must be positive");
        }
        if (volumeCuft <= 0) {
            throw new IllegalArgumentException("order " + id + " volume_cuft must be positive");
        }
        if (origin == null || origin.isBlank()) {
            throw new IllegalArgumentException("order " + id + " origin is required");
        }
        if (destination == null || destination.isBlank()) {
            throw new IllegalArgumentException("order " + id + " destination is required");
        }
        if (pickupDate == null || deliveryDate == null) {
            throw new IllegalArgumentException("order " + id + " pickup/delivery dates are required");
        }
        if (pickupDate.isAfter(deliveryDate)) {
            throw new IllegalArgumentException("order " + id + " pickup_date must be <= delivery_date");
        }
    }

    public String laneKey() {
        return origin.trim() + "\u0001" + destination.trim() + "\u0001" + isHazmat;
    }
}
