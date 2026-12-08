#!/bin/sh
set -eu

if [ "${SCALEURL_PROCESS:-api}" = "worker" ]; then
  exec java -Dloader.main=com.scaleurl.analytics.worker.AnalyticsWorkerApplication -jar /app/scaleurl.jar
fi

exec java -jar /app/scaleurl.jar
