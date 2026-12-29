
import MetricCard from '../components/MetricCard'
import BatteryCard from '../components/BatteryCard'
import { useGrid } from '../context/GridContext'

function Dashboard() {
  const { snapshot } = useGrid()

  const solarGeneration =
    snapshot?.regions.reduce(
      (total, region) => total + region.generationKw,
      0
    ) ?? 0

  const energyDemand =
    snapshot?.regions.reduce(
      (total, region) => total + region.demandKw,
      0
    ) ?? 0

  const connectedDevices = snapshot?.nodes.length ?? 0

  const batteryDevices =
    snapshot?.nodes.filter((node) => node.deviceType === 'BATTERY') ?? []

  const batteryCount = (state: string) =>
    batteryDevices.filter((device) => device.batteryState === state).length

  const batteryValue = (state: string) =>
    snapshot ? String(batteryCount(state)) : '--'

  return (
    <div className="dashboard">
      <div className="welcome-section">
        <h2>Microgrid Overview</h2>
        <p>
          Monitor solar power generation, electricity consumption,
          battery storage and connected devices in one place.
        </p>
      </div>

      <div className="metrics-grid">
        <MetricCard
          title="Solar Generation"
          value={String(solarGeneration)}
          unit="kW"
          icon="☀️"
          description="Total solar power generated"
        />

        <MetricCard
          title="Energy Demand"
          value={String(energyDemand)}
          unit="kW"
          icon="⚡"
          description="Current electricity demand"
        />

        <MetricCard
          title="Connected Devices"
          value={String(connectedDevices)}
          unit="Devices"
          icon="📡"
          description="Devices connected to the grid"
        />

        <BatteryCard />
      </div>

      <div className="battery-states-section">
        <h2>Battery State Overview</h2>
        <p>Live battery states reported by backend telemetry.</p>

        <div className="metrics-grid">
          <MetricCard
            title="Charging"
            value={batteryValue('CHARGING')}
            unit="Batteries"
            icon="🔋"
            description="Batteries currently charging"
          />

          <MetricCard
            title="Discharging"
            value={batteryValue('DISCHARGING')}
            unit="Batteries"
            icon="⚡"
            description="Batteries supplying power"
          />

          <MetricCard
            title="Idle"
            value={batteryValue('IDLE')}
            unit="Batteries"
            icon="⏸️"
            description="Batteries currently idle"
          />

          <MetricCard
            title="Fault"
            value={batteryValue('FAULT')}
            unit="Batteries"
            icon="⚠️"
            description="Batteries reporting a fault"
          />
        </div>
      </div>
    </div>
  )
}

export default Dashboard
