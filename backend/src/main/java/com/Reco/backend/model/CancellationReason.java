package com.Reco.backend.model;

/** Identifies why an order was cancelled so customer notifications stay accurate. */
public enum CancellationReason {
    CUSTOMER,
    PAYMENT_TIMEOUT,
    ADMIN
}
