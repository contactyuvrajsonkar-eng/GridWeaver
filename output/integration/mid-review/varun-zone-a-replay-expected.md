# Zone-a regional readings from the 20-event replay

Replay run `replay-436a03b9451548bc8e53ea8b838ee39a`. Each device contributed only its highest-sequence event.

| Field | Expected value for zone-a |
| --- | --- |
| generationKw | 0.5 kW |
| demandKw | 3.0 kW |
| batteryPowerKw | +2.0 kW (discharging) |
| ratedImportCapacityKw | 100 kW (agreed simulation capacity) |
| gridLoadPct | 2.5% |
| surplusPct | 0% |
| netImportKw | 0.5 kW (3.0 − 0.5 − 2.0) |

Before battery discharge, demand exceeds generation by 2.5 kW. This uses 2.5% of the 100 kW simulation capacity and leaves zero surplus. The battery supplies 2.0 kW of that demand, leaving 0.5 kW to import. For missing or zero capacity, expect `gridLoadPct: null` and `metricStatus: NO_CAPACITY`.

**Live regional metrics — PASS (7/7).** After the 20-event replay on backend `166383b`, `GET /api/metrics` returned one `zone-a` entry. Generation was 0.5 kW, demand was 3.0 kW, demand before battery discharge was 2.5 kW, and net import was 0.5 kW. Grid load was 2.5%, surplus was 0%, and `metricStatus` was `OK`. [Saved API response](../zone-a-metrics-166383b-12990-30155.json)

**Regional snapshot — Partial match (3/7).** On backend `166383b`, the `zone-a` entry in `GET /api/snapshot` matched the verified metrics for `generationKw` (0.5 kW), `demandKw` (3.0 kW), and `gridLoadPct` (2.5%). The entry omitted `netDemandBeforeBatteryKw`, `netImportKw`, `surplusPct`, and `metricStatus`. [Saved snapshot response](../zone-a-snapshot-166383b-9045-25044.json)
