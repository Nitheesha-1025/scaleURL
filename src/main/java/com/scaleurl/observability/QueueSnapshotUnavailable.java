package com.scaleurl.observability;

final class QueueSnapshotUnavailable {

    private QueueSnapshotUnavailable() {
    }

    static QueueSnapshot both(String detail) {
        return new QueueSnapshot(GaugeReading.unavailable(detail), GaugeReading.unavailable(detail));
    }
}
