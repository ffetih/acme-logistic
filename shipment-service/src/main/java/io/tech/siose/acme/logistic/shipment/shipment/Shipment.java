package io.tech.siose.acme.logistic.shipment.shipment;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.MappedCollection;
import org.springframework.data.relational.core.mapping.Table;

/**
 * The shipment aggregate: what goes to one dealer for one order. Its lines keep the order's
 * {@code lineId}, the key acme-reporting will use to join orders and deliveries.
 */
@Table(schema = "shipment", name = "shipment")
public record Shipment(
        @Id UUID id,
        @Version Integer version,
        UUID orderId,
        String customerCode,
        String dealerCode,
        ShipmentStatus status,
        Instant placedAt,
        LocalDate plannedDeliveryDate,
        Instant createdAt,

        @MappedCollection(idColumn = "shipment_id", keyColumn = "line_no")
        List<ShipmentLine> lines) {}
