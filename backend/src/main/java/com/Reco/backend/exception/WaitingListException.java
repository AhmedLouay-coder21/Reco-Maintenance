package com.Reco.backend.exception;

/** A waiting-list request that cannot be accepted, e.g. a duplicate join. */
public class WaitingListException extends RuntimeException {

    public WaitingListException(String message) {
        super(message);
    }
}
