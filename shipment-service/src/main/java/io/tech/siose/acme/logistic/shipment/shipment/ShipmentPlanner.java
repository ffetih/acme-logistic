package io.tech.siose.acme.logistic.shipment.shipment;

import io.tech.siose.acme.logistic.shipment.order.OrderPlacedMessage;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Turns an order into a shipment, at most once per order.
 *
 * <p>Kafka may deliver an order twice (the producer's outbox sends again after a crash, or our
 * consumer dies before committing its offset). Two guards make that harmless:
 *
 * <ol>
 *   <li>the check below: an order that already has a shipment is skipped;
 *   <li>the unique {@code order_id} in the database, for the rare race the check can't see. Then
 *       the insert fails, the error handler retries, and on the retry the check skips it.
 * </ol>
 *
 * Messages with the same key (the order id) are on the same partition and handled one after the
 * other, so in practice the first guard is enough.
 */
@Service
public class ShipmentPlanner {

    private static final Logger log = LoggerFactory.getLogger(ShipmentPlanner.class);

    private final ShipmentRepository shipments;

    ShipmentPlanner(ShipmentRepository shipments) {
        this.shipments = shipments;
    }

    @Transactional
    public Optional<Shipment> planFor(OrderPlacedMessage order) {
        if (shipments.existsByOrderId(order.orderId())) {
            log.info("Order {} already has a shipment: duplicate delivery ignored", order.orderId());
            return Optional.empty();
        }
        List<ShipmentLine> lines = order.lines().stream()
                .map(line -> new ShipmentLine(line.lineId(), line.sku(), line.quantity()))
                .toList();
        Shipment shipment = shipments.save(new Shipment(
                UUID.randomUUID(),
                null,
                order.orderId(),
                order.customerCode(),
                order.dealerCode(),
                ShipmentStatus.PLANNED,
                order.placedAt(),
                DeliveryPromise.plannedDelivery(order.dealerCode(), order.placedAt()),
                Instant.now(),
                lines));
        log.info(
                "Planned shipment {} for order {} of {}, delivery {}",
                shipment.id(),
                order.orderId(),
                order.dealerCode(),
                shipment.plannedDeliveryDate());
        return Optional.of(shipment);
    }
}
