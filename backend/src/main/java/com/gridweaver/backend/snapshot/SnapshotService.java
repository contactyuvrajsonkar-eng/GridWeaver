package com.gridweaver.backend.snapshot;
import com.gridweaver.backend.config.DeviceCoordinateProperties;
import com.gridweaver.backend.api.SnapshotResponse;

import com.gridweaver.backend.api.NodeView;
import com.gridweaver.backend.api.RegionView;
import com.gridweaver.backend.api.TransferView;
import com.gridweaver.backend.api.MetricsView;

import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import com.gridweaver.backend.ingestion.IngestionMetrics;
import com.gridweaver.backend.region.RegionalMetricsService;
import com.gridweaver.backend.state.DeviceStateStore;

@Service
public class SnapshotService {
	private final DeviceStateStore store;
	private final IngestionMetrics ingestionMetrics;
	private final RegionalMetricsService regionalMetricsService;
	private final DeviceCoordinateProperties coordinateProperties;

	public SnapshotService(DeviceStateStore store, IngestionMetrics ingestionMetrics,
			RegionalMetricsService regionalMetricsService,DeviceCoordinateProperties coordinateProperties) {
		this.store = store;
		this.ingestionMetrics = ingestionMetrics;
		this.regionalMetricsService = regionalMetricsService;
		this.coordinateProperties=coordinateProperties;
	}

	public SnapshotResponse getSnapshot() {
		List<NodeView> nodes = store.getAll().values().stream().map(state -> {
			var event = state.getLatestEvent();

			var coordinates = coordinateProperties.getDevices().get(event.deviceId());

			Double latitude = coordinates == null ? null : coordinates.getLatitude();
			Double longitude = coordinates == null ? null : coordinates.getLongitude();

			return new NodeView(event.deviceId(), event.deviceType(), event.regionId(), latitude, longitude, "ONLINE",
					state.getBatteryState() == null ? null : state.getBatteryState().name(),
					state.getLastAcceptedSequence(), event.observedAt(), event.generationKw(), event.demandKw(),
					event.batterySocPct(), event.batteryPowerKw(), event.fault());
		}).toList();
		long snapshotVersion = store.getSnapshotVersion();

		Instant generatedAt = Instant.now();
		List<RegionView> regions = regionalMetricsService.calculate().values().stream()
				.map(metric -> new RegionView(metric.regionId(), metric.generationKw(), metric.demandKw(),
						metric.gridLoadPct()))
				.toList();
		List<TransferView> transfers = List.of();
		MetricsView metrics = new MetricsView(ingestionMetrics.getParsedCount(), ingestionMetrics.getRejectedCount(),
				ingestionMetrics.getOversizedCount(), ingestionMetrics.getInvalidUtf8Count(),
				ingestionMetrics.getStaleCount(), ingestionMetrics.getMalformedJsonCount(),
				ingestionMetrics.getValidationFailedCount());
		return new SnapshotResponse(snapshotVersion, generatedAt, nodes, regions, transfers, metrics);
	}

	public MetricsView getMetrics() {
		return new MetricsView(ingestionMetrics.getParsedCount(), ingestionMetrics.getRejectedCount(),
				ingestionMetrics.getOversizedCount(), ingestionMetrics.getInvalidUtf8Count(),
				ingestionMetrics.getStaleCount(), ingestionMetrics.getMalformedJsonCount(),
				ingestionMetrics.getValidationFailedCount());
	}
}
