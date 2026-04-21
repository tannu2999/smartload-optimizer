package com.smartload.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.smartload.domain.Truck;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record TruckDto(
        @NotBlank String id,
        @JsonProperty("max_weight_lbs") @NotNull @Min(1) Integer maxWeightLbs,
        @JsonProperty("max_volume_cuft") @NotNull @Min(1) Integer maxVolumeCuft
) {
    public Truck toDomain() {
        return new Truck(id, maxWeightLbs, maxVolumeCuft);
    }
}
