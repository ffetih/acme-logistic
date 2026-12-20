package io.tech.siose.acme.logistic.shipment.order;

import io.tech.siose.acme.logistic.shipment.shipment.ShipmentPlanner;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads acme-ecommerce's {@code ecommerce.orders} topic. The value arrives as text and is parsed
 * here, into our own type, so that a broken message is an ordinary exception the error handler can
 * send to the dead-letter topic, with the original text intact.
 *
 * <p>Delivery is at least once: the same order can arrive twice. {@link ShipmentPlanner} makes that
 * harmless.
 */
@Component
class OrderPlacedListener {

    static final String TOPIC = "ecommerce.orders";

    private final JsonMapper json;
    private final ShipmentPlanner planner;

    OrderPlacedListener(JsonMapper json, ShipmentPlanner planner) {
        this.json = json;
        this.planner = planner;
    }

    @KafkaListener(topics = TOPIC)
    void on(String value) {
        OrderPlacedMessage order;
        try {
            order = json.readValue(value, OrderPlacedMessage.class);
        } catch (JacksonException e) {
            throw new InvalidOrderMessageException("not an OrderPlaced JSON object", e);
        }
        planner.planFor(order.requireValid());
    }
}
