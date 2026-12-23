package com.gridweaver.backend.api;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import java.time.Instant;
import java.util.List;
@RestController
@RequestMapping("/api")

public class SnapshotController {
@GetMapping("/snapshot")
public SnapshotResponse getSnapshot()
{
	long snapshotVersion = 1L;
	Instant generatedAt = Instant.now();
	List<NodeView> nodes = List.of(new NodeView("solar-demo", "SOLAR", "zone-a", 18.5204, 73.8567, "ONLINE", null),
			new NodeView("consumer-demo", "CONSUMER", "zone-a", 18.5210, 73.8570, "ONLINE", null),
			new NodeView("battery-demo", "BATTERY", "zone-b", 18.5300, 73.8600, "ONLINE", "CHARGING"));
	List<RegionView> regions = List.of(new RegionView("zone-a", 100.0, 60.0, 60.0),
			new RegionView("zone-b", 80.0, 50.0, 62.5));
	List<TransferView> transfers = List.of(
		    new TransferView("zone-a", "zone-b", 15.0)
		);
	MetricsView metrics = new MetricsView(45, 0, 0, 0);
	return new SnapshotResponse(snapshotVersion, generatedAt, nodes, regions, transfers, metrics);

}
}
