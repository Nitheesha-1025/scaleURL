package com.scaleurl.url;

public class ShortCodeAllocationException extends RuntimeException {

    public ShortCodeAllocationException() {
        super("Could not allocate a unique short code");
    }
}
