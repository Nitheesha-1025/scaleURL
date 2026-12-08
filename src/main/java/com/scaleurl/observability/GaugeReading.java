package com.scaleurl.observability;

public record GaugeReading(Double value, boolean available, String detail) {

    public static GaugeReading of(double value) {
        return new GaugeReading(value, true, null);
    }

    public static GaugeReading unavailable(String detail) {
        return new GaugeReading(null, false, detail);
    }
}
