
import EnergyChart from '../components/EnergyChart'
import MetricCard from '../components/MetricCard'
import BatteryCard from '../components/BatteryCard'
import { useGrid } from '../context/GridContext'

function Dashboard() {
  const { snapshot } = useGrid()
  const metrics = snapshot?.metrics

  const solarGeneration =
    snapshot?.regions.reduce((total, region) => total + region.generationKw, 0) ?? 0

  const energyDemand =
    snapshot?.regions.reduce((total, region) => total + region.demandKw, 0) ?? 0

  const connectedDevices = snapshot?.nodes.length ?? 0

  const metricValue = (value?: number) =>
    value === undefined ? '--' : String(value)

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

      <div className="ingestion-section">
        <h2>Ingestion Metrics</h2>
        <p>Monitor incoming telemetry events and ingestion errors.</p>

        <div className="metrics-grid">
          <MetricCard
            title="Parsed Events"
            value={metricValue(metrics?.parsed)}
            unit="Events"
            icon="📥"
            description="Successfully parsed events"
          />

          <MetricCard
            title="Rejected Events"
            value={metricValue(metrics?.rejected)}
            unit="Events"
            icon="⚠️"
            description="Total rejected events"
          />

          <MetricCard
            title="Malformed JSON"
            value={metricValue(metrics?.malformedJson)}
            unit="Errors"
            icon="📄"
            description="Invalid JSON messages"
          />

          <MetricCard
            title="Validation Failed"
            value={metricValue(metrics?.validationFailed)}
            unit="Errors"
            icon="❌"
            description="Events that failed validation"
          />

          <MetricCard
            title="Oversized Messages"
            value={metricValue(metrics?.oversized)}
            unit="Errors"
            icon="📦"
            description="Messages exceeding size limits"
          />

          <MetricCard
            title="Invalid UTF-8"
            value={metricValue(metrics?.invalidUtf8)}
            unit="Errors"
            icon="🔤"
            description="Invalid text encoding"
          />

          <MetricCard
            title="Stale Events"
            value={metricValue(metrics?.stale)}
            unit="Events"
            icon="⌛"
            description="Stale telemetry events"
          />
        </div>
      </div>

      <EnergyChart />
    </div>
  )
}

export default Dashboard
