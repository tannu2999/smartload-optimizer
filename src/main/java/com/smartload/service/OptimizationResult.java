package com.smartload.service;

import java.util.List;

public record OptimizationResult(
        List<String> selectedOrderIds,
        long totalPayoutCents,
        long totalWeightLbs,
        long totalVolumeCuft
) {
    public static OptimizationResult empty() {
        return new OptimizationResult(List.of(), 0L, 0L, 0L);
    }
}
