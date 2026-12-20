package io.tech.siose.acme.logistic.shipment.order;

/** The message can't be turned into an order, now or ever. */
public class InvalidOrderMessageException extends RuntimeException {

    public InvalidOrderMessageException(String message) {
        super(message);
    }

    public InvalidOrderMessageException(String message, Throwable cause) {
        super(message, cause);
    }
}
