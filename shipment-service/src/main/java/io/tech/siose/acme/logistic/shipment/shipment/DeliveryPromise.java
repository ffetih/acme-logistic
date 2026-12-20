package io.tech.siose.acme.logistic.shipment.shipment;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * When the dealer can expect the goods. The warehouse is in İstanbul: dealers there (plate code
 * 34, the middle of the dealer code {@code DNN-34-0012}) get it the next day, everyone else the day
 * after. The day an order is placed counts in Turkish time, not UTC.
 */
public final class DeliveryPromise {

    static final ZoneId TURKEY = ZoneId.of("Europe/Istanbul");
    private static final String WAREHOUSE_PROVINCE = "34";

    private DeliveryPromise() {}

    public static LocalDate plannedDelivery(String dealerCode, Instant placedAt) {
        String province = dealerCode.substring(4, 6);
        int days = WAREHOUSE_PROVINCE.equals(province) ? 1 : 2;
        return placedAt.atZone(TURKEY).toLocalDate().plusDays(days);
    }
}
