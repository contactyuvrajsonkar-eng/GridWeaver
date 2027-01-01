package com.gridweaver.backend.region;

public record RegionalMetrics(String regionId, Double generationKw, Double demandKw, Double netDemandBeforeBatteryKw,
		Double netImportKw, Double gridLoadPct, Double surplusPct, String metricStatus) {

}
