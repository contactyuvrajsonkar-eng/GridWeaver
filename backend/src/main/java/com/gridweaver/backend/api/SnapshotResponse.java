package com.gridweaver.backend.api;
import java.time.Instant;
import java.util.List;
public record SnapshotResponse(long snapshotVersion ,Instant generatedAt,List<NodeView> nodes,List<RegionView> regions,List<TransferView> transfers,MetricsView metrics ) {

}
