package com.smartload.api;

import com.smartload.api.dto.OptimizeRequest;
import com.smartload.api.dto.OptimizeResponse;
import com.smartload.api.dto.OrderDto;
import com.smartload.domain.Order;
import com.smartload.domain.Truck;
import com.smartload.service.LoadOptimizerService;
import com.smartload.service.OptimizationResult;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@RestController
@RequestMapping("/api/v1/load-optimizer")
public class LoadOptimizerController {

    private final LoadOptimizerService optimizer;

    public LoadOptimizerController(LoadOptimizerService optimizer) {
        this.optimizer = optimizer;
    }

    @PostMapping("/optimize")
    public ResponseEntity<OptimizeResponse> optimize(@Valid @RequestBody OptimizeRequest request) {
        Truck truck = request.truck().toDomain();
        List<Order> orders = request.orders().stream().map(OrderDto::toDomain).toList();

        OptimizationResult result = optimizer.optimize(truck, orders);

        OptimizeResponse body = new OptimizeResponse(
                truck.id(),
                result.selectedOrderIds(),
                result.totalPayoutCents(),
                result.totalWeightLbs(),
                result.totalVolumeCuft(),
                utilizationPercent(result.totalWeightLbs(), truck.maxWeightLbs()),
                utilizationPercent(result.totalVolumeCuft(), truck.maxVolumeCuft())
        );
        return ResponseEntity.ok(body);
    }

    private static double utilizationPercent(long used, long capacity) {
        if (capacity == 0) return 0.0;
        return BigDecimal.valueOf(used)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(capacity), 2, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
