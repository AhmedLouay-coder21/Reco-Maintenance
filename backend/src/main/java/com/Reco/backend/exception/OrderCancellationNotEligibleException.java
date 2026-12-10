package com.Reco.backend.exception;

/** Raised when an order cannot enter the customer cancellation transition. */
public class OrderCancellationNotEligibleException extends OrderNotEligibleException {

    public OrderCancellationNotEligibleException(String message) {
        super(message);
    }
}
