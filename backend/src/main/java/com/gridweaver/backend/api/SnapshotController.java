package com.gridweaver.backend.api;

import com.gridweaver.backend.snapshot.SnapshotService;

import com.gridweaver.backend.region.RegionalMetricsService;

import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import java.util.List;

@RestController
@RequestMapping("/api")

public class SnapshotController {
	private final SnapshotService snapshotService;
	private final RegionalMetricsService regionalMetricsService;

	public SnapshotController(SnapshotService snapshotService, RegionalMetricsService regionalMetricsService) {
		this.snapshotService = snapshotService;
		this.regionalMetricsService = regionalMetricsService;
	}

	@GetMapping("/snapshot")
	public SnapshotResponse getSnapshot() {
		return snapshotService.getSnapshot();

	}

	@GetMapping("/metrics")
	public RegionalMetricsResponse getRegionalMetrics() {

		return new RegionalMetricsResponse(List.copyOf(regionalMetricsService.calculate().values()));

	}
}
