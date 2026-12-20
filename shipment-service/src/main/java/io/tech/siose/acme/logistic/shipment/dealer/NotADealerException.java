package io.tech.siose.acme.logistic.shipment.dealer;

/** The caller's token does not prove a dealer of a customer this app serves. */
public class NotADealerException extends RuntimeException {

    public NotADealerException(String message) {
        super(message);
    }
}
