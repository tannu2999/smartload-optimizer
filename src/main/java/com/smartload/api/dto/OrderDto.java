package com.smartload.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.smartload.domain.Order;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.LocalDate;

public record OrderDto(
        @NotBlank String id,
        @JsonProperty("payout_cents") @NotNull @PositiveOrZero Long payoutCents,
        @JsonProperty("weight_lbs") @NotNull @Min(1) Integer weightLbs,
        @JsonProperty("volume_cuft") @NotNull @Min(1) Integer volumeCuft,
        @NotBlank String origin,
        @NotBlank String destination,
        @JsonProperty("pickup_date") @NotNull LocalDate pickupDate,
        @JsonProperty("delivery_date") @NotNull LocalDate deliveryDate,
        @JsonProperty("is_hazmat") @NotNull Boolean isHazmat
) {
    public Order toDomain() {
        return new Order(
                id,
                payoutCents,
                weightLbs,
                volumeCuft,
                origin,
                destination,
                pickupDate,
                deliveryDate,
                isHazmat
        );
    }
}
