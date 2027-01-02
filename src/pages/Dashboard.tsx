
import ConnectionStatus from '../components/ConnectionStatus'
import EnergyChart from '../components/EnergyChart'
import MetricCard from '../components/MetricCard'
import TransitionLog from '../components/TransitionLog'
import { useGrid } from '../context/GridContext'

function Dashboard() {
  const { snapshot, loading, error } = useGrid()

  const regions = snapshot?.regions ?? []
  const devices = snapshot?.nodes ?? []

  const totalGeneration = regions.reduce(
    (total, region) => total + region.generationKw,
    0
  )

  const totalDemand = regions.reduce(
    (total, region) => total + region.demandKw,
    0
  )

  const connectedDevices = devices.filter(
    (device) => device.connectionStatus === 'ONLINE'
  ).length

  const batteryDevices = devices.filter(
    (device) =>
      device.deviceType === 'BATTERY' &&
      typeof device.batterySocPct === 'number'
  )

  const averageBattery = batteryDevices.length
    ? batteryDevices.reduce(
        (total, device) => total + (device.batterySocPct ?? 0),
        0
      ) / batteryDevices.length
    : null

  const validGridLoads = regions
    .map((region) => region.gridLoadPct)
    .filter((value): value is number => 
      typeof value === 'number' && Number.isFinite(value)
    )

  const averageGridLoad = validGridLoads.length
    ? validGridLoads.reduce((total, value) => total + value, 0) /
      validGridLoads.length
    : null

  const isConnected = !loading && !error && snapshot !== null

  return (
    <div className="dashboard">
      <div className="welcome-section">
        <h2>Microgrid Overview</h2>
        <p>
          Monitor solar power generation, electricity consumption,
          battery storage and connected devices in one place.
        </p>
      </div>

      {error && (
        <p className="error-message">
          Unable to load grid data: {error}
        </p>
      )}

      <div className="metrics-grid">
        <MetricCard
          title="Solar Generation"
          value={totalGeneration.toFixed(1)}
          unit="kW"
          icon="☀️"
          description="Total solar power generated"
        />

        <MetricCard
          title="Energy Demand"
          value={totalDemand.toFixed(1)}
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

        <MetricCard
          title="Battery Status"
          value={averageBattery === null ? '--' : averageBattery.toFixed(1)}
          unit="%"
          icon="🔋"
          description="Average battery charge level"
        />

        <MetricCard
          title="Grid Load"
          value={averageGridLoad === null ? 'N/A' : averageGridLoad.toFixed(1)}
          unit={averageGridLoad === null ? '' : '%'}
          icon="📊"
          description="Average grid load across regions"
        />
      </div>

      <EnergyChart />

      <TransitionLog />

      <ConnectionStatus
        isConnected={isConnected}
        lastUpdated={
          snapshot?.generatedAt
            ? new Date(snapshot.generatedAt).toLocaleTimeString()
            : 'Waiting for data'
        }
      />
    </div>
  )
}

export default Dashboard
