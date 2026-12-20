package io.tech.siose.acme.logistic.shipment.shipment;

import java.util.UUID;
import org.springframework.data.relational.core.mapping.Table;

@Table(schema = "shipment", name = "shipment_line")
public record ShipmentLine(UUID lineId, String sku, int quantity) {}
