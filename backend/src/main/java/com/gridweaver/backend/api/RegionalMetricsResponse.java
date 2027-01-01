package com.gridweaver.backend.api;
import java.util.List;
import com.gridweaver.backend.region.RegionalMetrics;
public record RegionalMetricsResponse(List<RegionalMetrics> regions) {
	

}
