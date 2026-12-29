package com.gridweaver.backend.api;
import com.gridweaver.backend.ingestion.IngestionMetrics;
import com.gridweaver.backend.state.DeviceStateStore;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import java.time.Instant;
import java.util.List;
@RestController
@RequestMapping("/api")


public class SnapshotController {
	private final DeviceStateStore store;
	private final IngestionMetrics ingestionMetrics;
	public SnapshotController(DeviceStateStore store, IngestionMetrics ingestionMetrics) {
	    this.store = store;
	    this.ingestionMetrics = ingestionMetrics;
	}

	@GetMapping("/snapshot")
	public SnapshotResponse getSnapshot() {
		List<NodeView> nodes = store.getAll().values().stream().map(event -> new NodeView(event.getLatestEvent().deviceId(),
				event.getLatestEvent().deviceType(), event.getLatestEvent().regionId(), null, null, "ONLINE",event.getBatteryState() == null
					    ? null
					    	    : event.getBatteryState().name() )).toList();
	long snapshotVersion = store.getSnapshotVersion();
	Instant generatedAt = Instant.now();
	List<RegionView> regions = List.of();
	List<TransferView> transfers = List.of();
	MetricsView metrics = new MetricsView(ingestionMetrics.getParsedCount(), ingestionMetrics.getRejectedCount(),ingestionMetrics.getOversizedCount(), ingestionMetrics.getInvalidUtf8Count(),
			ingestionMetrics.getStaleCount(),ingestionMetrics.getMalformedJsonCount(),ingestionMetrics.getValidationFailedCount());
	return new SnapshotResponse(snapshotVersion, generatedAt, nodes, regions, transfers, metrics);

}
}
