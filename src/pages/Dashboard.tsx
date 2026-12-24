import EnergyChart from '../components/EnergyChart'
import MetricCard from '../components/MetricCard'
import BatteryCard from '../components/BatteryCard'
import { useGrid } from '../context/GridContext'

function Dashboard() {
  const { snapshot } = useGrid()

  const solarGeneration =
    snapshot?.regions.reduce((total, region) => total + region.generationKw, 0) ?? 0

  const energyDemand =
    snapshot?.regions.reduce((total, region) => total + region.demandKw, 0) ?? 0

  const connectedDevices = snapshot?.nodes.length ?? 0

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

      <EnergyChart />
    </div>
  )
}

export default Dashboard