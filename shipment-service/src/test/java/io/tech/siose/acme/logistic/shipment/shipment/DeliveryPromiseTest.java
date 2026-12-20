package io.tech.siose.acme.logistic.shipment.shipment;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Delivery promise: next day in İstanbul, two days elsewhere, in Turkish time")
class DeliveryPromiseTest {

    @Test
    @DisplayName("An İstanbul dealer (34) gets it the next day")
    void istanbulNextDay() {
        assertThat(DeliveryPromise.plannedDelivery("DNN-34-0012", Instant.parse("2026-12-21T09:00:00Z")))
                .isEqualTo(LocalDate.parse("2026-12-22"));
    }

    @Test
    @DisplayName("An Ankara dealer (06) gets it in two days")
    void elsewhereTwoDays() {
        assertThat(DeliveryPromise.plannedDelivery("DNN-06-0003", Instant.parse("2026-12-21T09:00:00Z")))
                .isEqualTo(LocalDate.parse("2026-12-23"));
    }

    @Test
    @DisplayName("22:30 UTC is already the next day in Türkiye (UTC+3)")
    void dayCountsInTurkishTime() {
        assertThat(DeliveryPromise.plannedDelivery("DNN-34-0012", Instant.parse("2026-12-21T22:30:00Z")))
                .isEqualTo(LocalDate.parse("2026-12-23"));
    }
}
