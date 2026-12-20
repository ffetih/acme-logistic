package io.tech.siose.acme.logistic.shipment.order;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * acme-ecommerce's OrderPlaced event, as this service reads it: our own type, with only the fields
 * a shipment needs. Prices and totals are ignored, and so is the {@code __TypeId__} header that
 * names ecommerce's Java class: we never load their classes, we read their JSON.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderPlacedMessage(
        UUID orderId, String customerCode, String dealerCode, Instant placedAt, List<Line> lines) {

    private static final Pattern DEALER_CODE = Pattern.compile("^[A-Z]{3}-\\d{2}-\\d{4}$");

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Line(UUID lineId, String sku, int quantity) {}

    /** A message that fails here will never succeed: no retry, straight to the dead-letter topic. */
    OrderPlacedMessage requireValid() {
        if (orderId == null || customerCode == null || placedAt == null) {
            throw new InvalidOrderMessageException("orderId, customerCode and placedAt are required");
        }
        if (dealerCode == null || !DEALER_CODE.matcher(dealerCode).matches()) {
            throw new InvalidOrderMessageException("not a dealer code: " + dealerCode);
        }
        if (lines == null || lines.isEmpty()) {
            throw new InvalidOrderMessageException("order " + orderId + " has no lines");
        }
        for (Line line : lines) {
            if (line.lineId() == null || line.sku() == null || line.quantity() <= 0) {
                throw new InvalidOrderMessageException("order " + orderId + " has an invalid line");
            }
        }
        return this;
    }
}
