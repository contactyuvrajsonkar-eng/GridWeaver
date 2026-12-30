\# Zone-a regional readings from the 20-event replay



Replay run `replay-436a03b9451548bc8e53ea8b838ee39a`. Each device contributed only its highest-sequence event.



| Field | Expected value for zone-a |

| --- | --- |

| generationKw | 0.5 kW |

| demandKw | 3.0 kW |

| batteryPowerKw | +2.0 kW (discharging) |

| netImportKw | 0.5 kW (3.0 − 0.5 − 2.0) |



\*\*Grid load — Pending capacity confirmation.\*\* Demand before battery discharge exceeds generation by 2.5 kW. Once the configured capacity is known, calculate `gridLoadPct = 100 × 2.5 / ratedImportCapacityKw`. For missing or zero capacity, expect `gridLoadPct: null` and `metricStatus: NO\_CAPACITY`.



\*\*Backend comparison — Pending.\*\* These values were verified from the replay. Compare them with the `zone-a` entry in `/api/snapshot` once the backend returns regional data.

