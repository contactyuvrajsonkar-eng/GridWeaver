
export type DeviceType = 'SOLAR' | 'BATTERY' | 'CONSUMER'

export type BatteryState =
  | 'CHARGING'
  | 'DISCHARGING'
  | 'IDLE'
  | 'FAULT'

export interface GridDevice {
  deviceId: string
  deviceType: DeviceType
  regionId: string
  latitude?: number | null
  longitude?: number | null
  connectionStatus: string

  batteryState?: BatteryState
  batterySocPct?: number
  batteryPowerKw?: number
  fault?: string | null
  lastSequence?: number
  lastObservedAt?: string
}

export interface GridRegion {
  regionId: string
  generationKw: number
  demandKw: number
  gridLoadPct: number | null
  metricStatus?: string | null
}

export interface GridTransfer {
  fromRegionId: string
  toRegionId: string
  powerKw: number
}

export interface GridIngestionMetrics {
  parsed: number
  rejected: number
  oversized: number
  invalidUtf8: number
  stale: number
  malformedJson: number
  validationFailed: number
}

export interface GridSnapshot {
  snapshotVersion: number
  generatedAt: string
  nodes: GridDevice[]
  regions: GridRegion[]
  transfers: GridTransfer[]
  metrics: GridIngestionMetrics
}
