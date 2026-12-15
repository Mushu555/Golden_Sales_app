package com.goldensales.sales.client;

/**
 * The request refers to a product or customer that does not exist, is inactive or
 * cannot be sold (for example, not enough stock). Maps to a 4xx, unlike
 * {@link DownstreamServiceException}, which means the other service failed.
 */
public class InvalidReferenceException extends RuntimeException {

    private final int status;

    public InvalidReferenceException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
