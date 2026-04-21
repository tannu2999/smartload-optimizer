package com.smartload.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record OptimizeRequest(
        @NotNull @Valid TruckDto truck,
        @NotNull @Size(max = 22, message = "orders list must not exceed 22 entries")
        @Valid List<OrderDto> orders
) {
}
