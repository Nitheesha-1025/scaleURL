package com.scaleurl.analytics;

public final class AnalyticsTopology {

    public static final String EXCHANGE = "scaleurl.clicks";
    public static final String ROUTING_KEY = "click.recorded";
    public static final String QUEUE = "scaleurl.clicks";
    public static final String DEAD_LETTER_EXCHANGE = "scaleurl.clicks.dlx";
    public static final String DEAD_LETTER_ROUTING_KEY = "click.dead";
    public static final String DEAD_LETTER_QUEUE = "scaleurl.clicks.dlq";

    private AnalyticsTopology() {
    }
}
