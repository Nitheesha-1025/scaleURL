package com.scaleurl.ratelimit;

public class RateLimitUnavailableException extends RuntimeException {

    public RateLimitUnavailableException() {
        super("The request could not be completed");
    }
}
