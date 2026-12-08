package com.scaleurl.url;

public class ShortCodeNotFoundException extends RuntimeException {

    public ShortCodeNotFoundException() {
        super("Short code was not found");
    }
}
