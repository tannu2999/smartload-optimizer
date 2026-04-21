package com.smartload.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class LoadOptimizerControllerTest {

    @Autowired
    WebApplicationContext ctx;

    @Autowired
    ObjectMapper mapper;

    private MockMvc mvc() {
        return MockMvcBuilders.webAppContextSetup(ctx).build();
    }

    @Test
    void spec_sample_returns_expected_response() throws Exception {
        String body = """
            {
              "truck": {
                "id": "truck-123",
                "max_weight_lbs": 44000,
                "max_volume_cuft": 3000
              },
              "orders": [
                {"id":"ord-001","payout_cents":250000,"weight_lbs":18000,"volume_cuft":1200,
                 "origin":"Los Angeles, CA","destination":"Dallas, TX",
                 "pickup_date":"2025-12-05","delivery_date":"2025-12-09","is_hazmat":false},
                {"id":"ord-002","payout_cents":180000,"weight_lbs":12000,"volume_cuft":900,
                 "origin":"Los Angeles, CA","destination":"Dallas, TX",
                 "pickup_date":"2025-12-04","delivery_date":"2025-12-10","is_hazmat":false},
                {"id":"ord-003","payout_cents":320000,"weight_lbs":30000,"volume_cuft":1800,
                 "origin":"Los Angeles, CA","destination":"Dallas, TX",
                 "pickup_date":"2025-12-06","delivery_date":"2025-12-08","is_hazmat":true}
              ]
            }
            """;

        mvc().perform(post("/api/v1/load-optimizer/optimize")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.truck_id").value("truck-123"))
                .andExpect(jsonPath("$.total_payout_cents").value(430000))
                .andExpect(jsonPath("$.total_weight_lbs").value(30000))
                .andExpect(jsonPath("$.total_volume_cuft").value(2100))
                .andExpect(jsonPath("$.utilization_weight_percent").value(68.18))
                .andExpect(jsonPath("$.utilization_volume_percent").value(70.0))
                .andExpect(jsonPath("$.selected_order_ids.length()").value(2));
    }

    @Test
    void missing_truck_returns_400() throws Exception {
        String body = """
            { "orders": [] }
            """;
        mvc().perform(post("/api/v1/load-optimizer/optimize")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalid_truck_weight_returns_400() throws Exception {
        String body = """
            {
              "truck": {"id":"t","max_weight_lbs":0,"max_volume_cuft":100},
              "orders": []
            }
            """;
        mvc().perform(post("/api/v1/load-optimizer/optimize")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void malformed_json_returns_400() throws Exception {
        mvc().perform(post("/api/v1/load-optimizer/optimize")
                        .contentType(MediaType.APPLICATION_JSON).content("not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void empty_orders_returns_zeros() throws Exception {
        String body = """
            {
              "truck": {"id":"t","max_weight_lbs":44000,"max_volume_cuft":3000},
              "orders": []
            }
            """;
        mvc().perform(post("/api/v1/load-optimizer/optimize")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total_payout_cents").value(0))
                .andExpect(jsonPath("$.selected_order_ids.length()").value(0));
    }

    @Test
    void health_endpoint_is_up() throws Exception {
        mvc().perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
