package io.tech.siose.acme.logistic.shipment.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.tech.siose.acme.logistic.shipment.TestcontainersConfiguration;
import io.tech.siose.acme.logistic.shipment.shipment.Shipment;
import io.tech.siose.acme.logistic.shipment.shipment.ShipmentRepository;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.Header;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * The consumer end to end, with messages shaped exactly like acme-ecommerce's: JSON text, the order
 * id as key, and ecommerce's {@code __TypeId__} header, which we must ignore.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, OrderToShipmentIT.EcommerceTopic.class})
@DisplayName("ecommerce.orders to shipments")
class OrderToShipmentIT {

    /** In production acme-ecommerce creates its topic; here the test plays acme-ecommerce. */
    @TestConfiguration(proxyBeanMethods = false)
    static class EcommerceTopic {

        @Bean
        NewTopic ecommerceOrders() {
            return TopicBuilder.name(OrderPlacedListener.TOPIC)
                    .partitions(3)
                    .replicas(1)
                    .build();
        }
    }

    @Autowired
    private KafkaTemplate<String, String> kafka;

    @Autowired
    private ShipmentRepository shipments;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private ConsumerFactory<?, ?> consumerFactory;

    @MockitoBean
    private JwtDecoder jwtDecoder; // no issuer discovery in tests

    @Test
    @DisplayName("An order becomes one planned shipment with its lines and delivery date")
    void orderBecomesShipment() throws Exception {
        UUID orderId = UUID.randomUUID();
        send(orderId.toString(), orderJson(orderId, "DNN-34-0012"));

        Shipment shipment = awaitShipment(orderId);
        assertThat(shipment.dealerCode()).isEqualTo("DNN-34-0012");
        assertThat(shipment.customerCode()).isEqualTo("DNN");
        assertThat(shipment.plannedDeliveryDate()).isEqualTo(LocalDate.parse("2026-12-22")); // İstanbul: next day
        assertThat(shipment.lines()).hasSize(2);
        assertThat(shipment.lines().getFirst().sku()).isEqualTo("DNN-YOG-001");
    }

    @Test
    @DisplayName("The same order delivered twice still makes exactly one shipment")
    void duplicateIsIgnored() throws Exception {
        UUID orderId = UUID.randomUUID();
        String json = orderJson(orderId, "DNN-06-0003");
        send(orderId.toString(), json);
        send(orderId.toString(), json);

        awaitShipment(orderId);
        await().during(Duration.ofSeconds(3))
                .atMost(Duration.ofSeconds(10))
                .until(() -> jdbc.sql("SELECT count(*) FROM shipment.shipment WHERE order_id = :id")
                                .param("id", orderId)
                                .query(Long.class)
                                .single()
                        == 1L);
    }

    @Test
    @DisplayName("A broken message goes to the dead-letter topic, and the next order is still handled")
    void poisonMessageGoesToDeadLetters() throws Exception {
        String poisonKey = "poison-" + UUID.randomUUID();
        send(poisonKey, "{this is not json");
        UUID nextOrder = UUID.randomUUID();
        send(nextOrder.toString(), orderJson(nextOrder, "NST-35-0004"));

        awaitShipment(nextOrder); // the consumer did not get stuck on the poison message

        Properties fromTheStart = new Properties();
        fromTheStart.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        List<ConsumerRecord<?, ?>> received = new ArrayList<>();
        try (Consumer<?, ?> consumer = consumerFactory.createConsumer("dlt-it", null, null, fromTheStart)) {
            consumer.subscribe(List.of("shipment-service.dlt"));
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                consumer.poll(Duration.ofMillis(500)).forEach(received::add);
                assertThat(received)
                        .anySatisfy(r -> assertThat(String.valueOf(r.key())).isEqualTo(poisonKey));
            });
        }
        ConsumerRecord<?, ?> dead = received.stream()
                .filter(r -> poisonKey.equals(String.valueOf(r.key())))
                .findFirst()
                .orElseThrow();
        assertThat(String.valueOf(dead.value())).isEqualTo("{this is not json"); // kept as it was
        // The listener's exception arrives wrapped in ListenerExecutionFailedException: the
        // dead-letter headers keep the wrapper and, separately, the real cause.
        assertThat(header(dead, KafkaHeaders.DLT_EXCEPTION_FQCN)).endsWith("ListenerExecutionFailedException");
        assertThat(header(dead, KafkaHeaders.DLT_EXCEPTION_CAUSE_FQCN)).endsWith("InvalidOrderMessageException");
        assertThat(header(dead, KafkaHeaders.DLT_EXCEPTION_MESSAGE)).contains("not an OrderPlaced JSON object");
    }

    private void send(String key, String value) throws Exception {
        ProducerRecord<String, String> record = new ProducerRecord<>(OrderPlacedListener.TOPIC, key, value);
        // What Spring Kafka's JSON converter in acme-ecommerce adds; this service must not care.
        record.headers()
                .add(
                        "__TypeId__",
                        "io.tech.siose.acme.ecommerce.ordering.OrderPlaced".getBytes(StandardCharsets.UTF_8));
        kafka.send(record).get();
    }

    private static String header(ConsumerRecord<?, ?> record, String name) {
        Header header = record.headers().lastHeader(name);
        assertThat(header).as("header %s", name).isNotNull();
        return new String(header.value(), StandardCharsets.UTF_8);
    }

    private Shipment awaitShipment(UUID orderId) {
        await().atMost(Duration.ofSeconds(30))
                .untilAsserted(
                        () -> assertThat(shipments.findByOrderId(orderId)).isPresent());
        return shipments.findByOrderId(orderId).orElseThrow();
    }

    /** acme-ecommerce's OrderPlaced, with prices that this service ignores. */
    private static String orderJson(UUID orderId, String dealerCode) {
        return """
                {"orderId":"%s","customerCode":"%s","dealerCode":"%s","placedAt":"2026-12-21T09:00:00Z",
                 "total":738.00,
                 "lines":[{"lineId":"%s","sku":"DNN-YOG-001","quantity":10,"unitPrice":45.00,"lineTotal":450.00},
                          {"lineId":"%s","sku":"DNN-AYR-001","quantity":24,"unitPrice":12.00,"lineTotal":288.00}]}
                """.formatted(orderId, dealerCode.substring(0, 3), dealerCode, UUID.randomUUID(), UUID.randomUUID());
    }
}
