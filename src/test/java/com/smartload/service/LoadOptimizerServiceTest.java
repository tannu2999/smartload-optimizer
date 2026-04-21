package com.smartload.service;

import com.smartload.domain.Order;
import com.smartload.domain.Truck;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class LoadOptimizerServiceTest {

    private final LoadOptimizerService service = new LoadOptimizerService();

    private static final LocalDate PICKUP = LocalDate.of(2025, 12, 5);
    private static final LocalDate DELIVERY = LocalDate.of(2025, 12, 9);

    private Truck truck() {
        return new Truck("truck-123", 44000, 3000);
    }

    private Order order(String id, long payout, int w, int v, boolean hazmat) {
        return new Order(id, payout, w, v, "Los Angeles, CA", "Dallas, TX",
                PICKUP, DELIVERY, hazmat);
    }

    @Test
    void empty_orders_returns_empty_result() {
        OptimizationResult r = service.optimize(truck(), List.of());
        assertThat(r.selectedOrderIds()).isEmpty();
        assertThat(r.totalPayoutCents()).isZero();
    }

    @Test
    void sample_from_spec_selects_ord_001_and_ord_002() {
        Order o1 = new Order("ord-001", 250000L, 18000, 1200,
                "Los Angeles, CA", "Dallas, TX",
                LocalDate.of(2025, 12, 5), LocalDate.of(2025, 12, 9), false);
        Order o2 = new Order("ord-002", 180000L, 12000, 900,
                "Los Angeles, CA", "Dallas, TX",
                LocalDate.of(2025, 12, 4), LocalDate.of(2025, 12, 10), false);
        Order o3 = new Order("ord-003", 320000L, 30000, 1800,
                "Los Angeles, CA", "Dallas, TX",
                LocalDate.of(2025, 12, 6), LocalDate.of(2025, 12, 8), true);

        OptimizationResult r = service.optimize(truck(), List.of(o1, o2, o3));

        assertThat(r.selectedOrderIds()).containsExactlyInAnyOrder("ord-001", "ord-002");
        assertThat(r.totalPayoutCents()).isEqualTo(430000L);
        assertThat(r.totalWeightLbs()).isEqualTo(30000L);
        assertThat(r.totalVolumeCuft()).isEqualTo(2100L);
    }

    @Test
    void hazmat_cannot_mix_with_non_hazmat() {
        // Hazmat order alone pays more than the combined non-hazmat group.
        Order hazmat = order("h1", 500000L, 10000, 500, true);
        Order nonHaz = order("n1", 100000L, 10000, 500, false);

        OptimizationResult r = service.optimize(truck(), List.of(hazmat, nonHaz));

        assertThat(r.selectedOrderIds()).containsExactly("h1");
        assertThat(r.totalPayoutCents()).isEqualTo(500000L);
    }

    @Test
    void different_lanes_cannot_be_combined() {
        Order la = order("la", 100000L, 10000, 500, false);
        Order ny = new Order("ny", 150000L, 10000, 500,
                "New York, NY", "Miami, FL", PICKUP, DELIVERY, false);

        OptimizationResult r = service.optimize(truck(), List.of(la, ny));

        // Best single-lane pick is "ny" (higher payout), not the combined sum.
        assertThat(r.selectedOrderIds()).containsExactly("ny");
        assertThat(r.totalPayoutCents()).isEqualTo(150000L);
    }

    @Test
    void time_window_conflict_rules_out_combination() {
        // pickup(a)=Dec 10, delivery(b)=Dec 5 -> max_pickup > min_delivery -> infeasible
        Order a = new Order("a", 100000L, 1000, 100, "A", "B",
                LocalDate.of(2025, 12, 10), LocalDate.of(2025, 12, 15), false);
        Order b = new Order("b", 200000L, 1000, 100, "A", "B",
                LocalDate.of(2025, 12, 1), LocalDate.of(2025, 12, 5), false);

        OptimizationResult r = service.optimize(truck(), List.of(a, b));

        // Cannot combine; pick the higher single.
        assertThat(r.selectedOrderIds()).containsExactly("b");
        assertThat(r.totalPayoutCents()).isEqualTo(200000L);
    }

    @Test
    void weight_capacity_respected() {
        Truck small = new Truck("t", 20000, 10000);
        Order a = order("a", 100000L, 15000, 100, false);
        Order b = order("b", 100000L, 15000, 100, false);

        OptimizationResult r = service.optimize(small, List.of(a, b));

        assertThat(r.selectedOrderIds()).hasSize(1);
        assertThat(r.totalWeightLbs()).isLessThanOrEqualTo(20000L);
    }

    @Test
    void volume_capacity_respected() {
        Truck small = new Truck("t", 100000, 1500);
        Order a = order("a", 100000L, 100, 1000, false);
        Order b = order("b", 100000L, 100, 1000, false);

        OptimizationResult r = service.optimize(small, List.of(a, b));

        assertThat(r.selectedOrderIds()).hasSize(1);
        assertThat(r.totalVolumeCuft()).isLessThanOrEqualTo(1500L);
    }

    @Test
    void single_order_exceeding_capacity_is_excluded() {
        Truck tiny = new Truck("t", 1000, 100);
        Order big = order("big", 100000L, 2000, 500, false);

        OptimizationResult r = service.optimize(tiny, List.of(big));

        assertThat(r.selectedOrderIds()).isEmpty();
        assertThat(r.totalPayoutCents()).isZero();
    }

    @Test
    void exact_capacity_boundary_is_accepted() {
        Truck t = new Truck("t", 10000, 500);
        Order exact = order("exact", 100000L, 10000, 500, false);

        OptimizationResult r = service.optimize(t, List.of(exact));

        assertThat(r.selectedOrderIds()).containsExactly("exact");
        assertThat(r.totalWeightLbs()).isEqualTo(10000L);
        assertThat(r.totalVolumeCuft()).isEqualTo(500L);
    }

    @Test
    void performance_22_orders_under_budget() {
        Random rng = new Random(42);
        List<Order> orders = new ArrayList<>();
        for (int i = 0; i < 22; i++) {
            orders.add(new Order(
                    "o-" + i,
                    100000L + rng.nextInt(400000),
                    1000 + rng.nextInt(4000),
                    100 + rng.nextInt(400),
                    "A, B", "C, D",
                    LocalDate.of(2025, 12, 1),
                    LocalDate.of(2025, 12, 15),
                    false
            ));
        }

        long start = System.nanoTime();
        OptimizationResult r = service.optimize(truck(), orders);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;

        assertThat(elapsedMs).isLessThan(800L);
        assertThat(r.totalWeightLbs()).isLessThanOrEqualTo(44000L);
        assertThat(r.totalVolumeCuft()).isLessThanOrEqualTo(3000L);
    }
}
