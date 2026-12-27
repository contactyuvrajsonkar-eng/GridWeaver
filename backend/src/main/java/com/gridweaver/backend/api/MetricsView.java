package com.gridweaver.backend.api;


public record MetricsView(long parsed,long rejected,long oversized,long invalidUtf8, long stale,long malformedJson,long validationFailed) {

}
