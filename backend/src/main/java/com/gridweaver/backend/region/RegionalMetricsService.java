package com.gridweaver.backend.region;

import java.util.Map;
import java.util.HashMap;
import com.gridweaver.backend.state.DeviceState;
import com.gridweaver.backend.telemetry.TelemetryEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.gridweaver.backend.state.DeviceStateStore;

@Component
public class RegionalMetricsService {

	private final DeviceStateStore store;
	private final double zoneACapacityKw;
	private final double zoneBCapacityKw;

	public RegionalMetricsService(DeviceStateStore store,
			@Value("${gridweaver.regions.zone-a.rated-import-capacity-kw:0}") double zoneACapacityKw,
			@Value("${gridweaver.regions.zone-b.rated-import-capacity-kw:0}") double zoneBCapacityKw) {

		this.store = store;
		this.zoneACapacityKw = zoneACapacityKw;
		this.zoneBCapacityKw = zoneBCapacityKw;
	}

	public Map<String, RegionalMetrics> calculate() {

		Map<String, Double> generationByRegion = new HashMap<>();
		Map<String, Double> demandByRegion = new HashMap<>();
		Map<String, Double> batteryPowerByRegion = new HashMap<>();

		for (DeviceState device : store.getAll().values()) {

			TelemetryEvent event = device.getLatestEvent();

			if (event.regionId() == null) {
				continue;
			}

			String regionId = event.regionId();

			if ("SOLAR".equals(event.deviceType())) {
			    generationByRegion.merge(
			        regionId,
			        event.generationKw() == null ? 0.0 : event.generationKw(),
			        Double::sum
			    );
			}

			if ("CONSUMER".equals(event.deviceType())) {
			    demandByRegion.merge(
			        regionId,
			        event.demandKw() == null ? 0.0 : event.demandKw(),
			        Double::sum
			    );
			}
			batteryPowerByRegion.merge(regionId,
					event.deviceType().equals("BATTERY") && event.batteryPowerKw() != null ? event.batteryPowerKw()
							: 0.0,
					Double::sum);
		}

		Map<String, RegionalMetrics> result = new HashMap<>();

		for (String regionId : batteryPowerByRegion.keySet()) {

		    double generation = generationByRegion.getOrDefault(regionId, 0.0);
		    double demand = demandByRegion.getOrDefault(regionId, 0.0);
		    double batteryPower = batteryPowerByRegion.getOrDefault(regionId, 0.0);

		    double netDemandBeforeBattery = demand - generation;
		    double netImport = Math.max(0, netDemandBeforeBattery - batteryPower);
		    double capacity = switch (regionId) {
		    case "zone-a" -> zoneACapacityKw;
		    case "zone-b" -> zoneBCapacityKw;
		    default -> 0.0;
		};
		Double gridLoadPct = null;
		Double surplusPct = null;
		String metricStatus = "OK";

		if (capacity <= 0) {
		    metricStatus = "NO_CAPACITY";
		} else {
		    gridLoadPct = 100.0 * Math.max(0, netDemandBeforeBattery) / capacity;
		    surplusPct = 100.0 * Math.max(0, -netDemandBeforeBattery) / capacity;
		}
		result.put(regionId, new RegionalMetrics(regionId, generation, demand, netDemandBeforeBattery, netImport,
				gridLoadPct, surplusPct, metricStatus));
		}
		return result;
	}

}
