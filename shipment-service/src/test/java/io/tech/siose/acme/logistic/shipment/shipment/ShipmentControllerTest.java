package io.tech.siose.acme.logistic.shipment.shipment;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.tech.siose.acme.logistic.shipment.ErrorHandling;
import io.tech.siose.acme.logistic.shipment.SecurityConfiguration;
import io.tech.siose.acme.logistic.shipment.dealer.DealerResolver;
import io.tech.siose.acme.logistic.shipment.dealer.DealerResolverTest;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ShipmentController.class)
@Import({SecurityConfiguration.class, ErrorHandling.class, DealerResolver.class})
@DisplayName("ShipmentController: a dealer sees its own shipments only")
class ShipmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ShipmentRepository shipments;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private static Shipment shipmentOf(String dealerCode) {
        return new Shipment(
                UUID.randomUUID(),
                0,
                UUID.randomUUID(),
                "DNN",
                dealerCode,
                ShipmentStatus.PLANNED,
                Instant.parse("2026-12-21T09:00:00Z"),
                LocalDate.parse("2026-12-22"),
                Instant.parse("2026-12-21T09:00:01Z"),
                List.of(new ShipmentLine(UUID.randomUUID(), "DNN-YOG-001", 10)));
    }

    @Test
    @DisplayName("No token: 401")
    void noToken() throws Exception {
        mockMvc.perform(get("/v1/shipments")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("A dealer lists its shipments")
    void listsOwnShipments() throws Exception {
        when(shipments.findByDealerCodeOrderByCreatedAtDesc("DNN-34-0012"))
                .thenReturn(List.of(shipmentOf("DNN-34-0012")));

        mockMvc.perform(get("/v1/shipments").with(jwt().jwt(DealerResolverTest.token("dnn-34-0012", "logistic.dnn"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].dealer").value("DNN-34-0012"))
                .andExpect(jsonPath("$[0].plannedDeliveryDate").value("2026-12-22"))
                .andExpect(jsonPath("$[0].lines[0].sku").value("DNN-YOG-001"));
    }

    @Test
    @DisplayName("Another dealer's shipment is a 404, not a 403")
    void otherDealersShipmentIsNotFound() throws Exception {
        Shipment ankara = shipmentOf("DNN-06-0003");
        when(shipments.findById(ankara.id())).thenReturn(Optional.of(ankara));

        mockMvc.perform(get("/v1/shipments/{id}", ankara.id())
                        .with(jwt().jwt(DealerResolverTest.token("dnn-34-0012", "logistic.dnn"))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("A token without the logistic role for the dealer's customer: 403")
    void needsTheLogisticRole() throws Exception {
        mockMvc.perform(get("/v1/shipments").with(jwt().jwt(DealerResolverTest.token("dnn-34-0012", "ecommerce.dnn"))))
                .andExpect(status().isForbidden());
    }
}
