package com.bm.copilot.common;

/** The request body is larger than the configured limit. Answered with 413. */
public class PayloadTooLargeException extends RuntimeException {

    public PayloadTooLargeException(String message) {
        super(message);
    }
}
