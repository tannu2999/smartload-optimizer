package com.smartload.service;

import com.smartload.domain.Order;
import com.smartload.domain.Truck;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Computes the revenue-maximizing subset of orders for a truck, subject to
 * weight, volume, route, hazmat, and time-window constraints.
 *
 * <p>Orders are first partitioned by lane key (origin, destination, hazmat flag)
 * since a single truck run can only carry mutually compatible orders.
 * Each partition is then solved independently via recursive backtracking with
 * capacity and time-window pruning. With n ≤ 22 and pruning, this completes
 * well under the 800ms budget.
 */
@Service
public class LoadOptimizerService {

    public OptimizationResult optimize(Truck truck, List<Order> orders) {
        if (orders == null || orders.isEmpty()) {
            return OptimizationResult.empty();
        }

        Map<String, List<Order>> lanes = partitionByLane(orders);

        BestState overallBest = new BestState();
        for (List<Order> lane : lanes.values()) {
            solveLane(truck, lane, overallBest);
        }

        if (overallBest.payoutCents < 0) {
            return OptimizationResult.empty();
        }
        return overallBest.toResult();
    }

    private Map<String, List<Order>> partitionByLane(List<Order> orders) {
        Map<String, List<Order>> lanes = new HashMap<>();
        for (Order o : orders) {
            lanes.computeIfAbsent(o.laneKey(), k -> new ArrayList<>()).add(o);
        }
        return lanes;
    }

    private void solveLane(Truck truck, List<Order> lane, BestState best) {
        Order[] arr = lane.toArray(new Order[0]);
        // Heuristic: explore higher-payout orders first to enable earlier pruning.
        java.util.Arrays.sort(arr, (a, b) -> Long.compare(b.payoutCents(), a.payoutCents()));

        long[] suffixPayout = new long[arr.length + 1];
        for (int i = arr.length - 1; i >= 0; i--) {
            suffixPayout[i] = suffixPayout[i + 1] + arr[i].payoutCents();
        }

        search(arr, 0, truck, 0L, 0L, 0L, null, null, new ArrayList<>(), suffixPayout, best);
    }

    private void search(
            Order[] arr,
            int idx,
            Truck truck,
            long weight,
            long volume,
            long payout,
            LocalDate maxPickup,
            LocalDate minDelivery,
            List<String> selected,
            long[] suffixPayout,
            BestState best
    ) {
        // Optimistic pruning: even if we take every remaining order, we can't beat current best.
        if (payout + suffixPayout[idx] <= best.payoutCents) {
            return;
        }

        if (idx == arr.length) {
            if (payout > best.payoutCents) {
                best.update(selected, payout, weight, volume);
            }
            return;
        }

        Order o = arr[idx];

        // Branch 1: include this order, if feasible.
        long newWeight = weight + o.weightLbs();
        long newVolume = volume + o.volumeCuft();
        if (newWeight <= truck.maxWeightLbs() && newVolume <= truck.maxVolumeCuft()) {
            LocalDate newMaxPickup = (maxPickup == null || o.pickupDate().isAfter(maxPickup))
                    ? o.pickupDate() : maxPickup;
            LocalDate newMinDelivery = (minDelivery == null || o.deliveryDate().isBefore(minDelivery))
                    ? o.deliveryDate() : minDelivery;

            if (!newMaxPickup.isAfter(newMinDelivery)) {
                selected.add(o.id());
                search(arr, idx + 1, truck, newWeight, newVolume, payout + o.payoutCents(),
                        newMaxPickup, newMinDelivery, selected, suffixPayout, best);
                selected.remove(selected.size() - 1);
            }
        }

        // Branch 2: skip this order.
        search(arr, idx + 1, truck, weight, volume, payout,
                maxPickup, minDelivery, selected, suffixPayout, best);
    }

    private static final class BestState {
        long payoutCents = -1L;
        long weightLbs;
        long volumeCuft;
        List<String> orderIds = List.of();

        void update(List<String> selected, long payout, long weight, long volume) {
            this.payoutCents = payout;
            this.weightLbs = weight;
            this.volumeCuft = volume;
            this.orderIds = new ArrayList<>(selected);
        }

        OptimizationResult toResult() {
            return new OptimizationResult(orderIds, payoutCents, weightLbs, volumeCuft);
        }
    }
}
