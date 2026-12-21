
import ConnectionStatus from '../components/ConnectionStatus'
import EnergyChart from '../components/EnergyChart'
import MetricCard from '../components/MetricCard'
import TransitionLog from '../components/TransitionLog'

function Dashboard() {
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
          value="850"
          unit="kW"
          icon="☀️"
          description="Total solar power generated"
        />

        <MetricCard
          title="Energy Demand"
          value="620"
          unit="kW"
          icon="⚡"
          description="Current electricity demand"
        />

        <MetricCard
          title="Connected Devices"
          value="128"
          unit="Devices"
          icon="📡"
          description="Devices connected to the grid"
        />

        <MetricCard
          title="Battery Status"
          value="75"
          unit="%"
          icon="🔋"
          description="Average battery charge level"
        />
      </div>

      <EnergyChart />

      <TransitionLog />

      <ConnectionStatus
        isConnected={true}
        lastUpdated="Just now"
      />
    </div>
  )
}

export default Dashboard
