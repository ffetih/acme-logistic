package io.tech.siose.acme.logistic.shipment.shipment;

import io.tech.siose.acme.logistic.shipment.dealer.Dealer;
import io.tech.siose.acme.logistic.shipment.dealer.DealerResolver;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A dealer's own shipments. The dealer comes from the access token, as in acme-ecommerce: another
 * dealer's shipment is a 404, so nobody learns that its id exists.
 */
@RestController
@RequestMapping("/v1/shipments")
class ShipmentController {

    private final ShipmentRepository shipments;
    private final DealerResolver dealers;

    ShipmentController(ShipmentRepository shipments, DealerResolver dealers) {
        this.shipments = shipments;
        this.dealers = dealers;
    }

    @GetMapping
    List<ShipmentView> mine(@AuthenticationPrincipal Jwt jwt) {
        Dealer dealer = dealers.from(jwt);
        return shipments.findByDealerCodeOrderByCreatedAtDesc(dealer.code()).stream()
                .map(ShipmentView::of)
                .toList();
    }

    @GetMapping("/{shipmentId}")
    ResponseEntity<ShipmentView> one(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID shipmentId) {
        Dealer dealer = dealers.from(jwt);
        return shipments
                .findById(shipmentId)
                .filter(shipment -> shipment.dealerCode().equals(dealer.code()))
                .map(ShipmentView::of)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    record ShipmentView(
            UUID id,
            UUID orderId,
            String dealer,
            ShipmentStatus status,
            LocalDate plannedDeliveryDate,
            List<ShipmentLine> lines) {

        static ShipmentView of(Shipment shipment) {
            return new ShipmentView(
                    shipment.id(),
                    shipment.orderId(),
                    shipment.dealerCode(),
                    shipment.status(),
                    shipment.plannedDeliveryDate(),
                    shipment.lines());
        }
    }
}
