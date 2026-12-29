
import MetricCard from '../components/MetricCard'
import EnergyChart from '../components/EnergyChart'
import { useGrid } from '../context/GridContext'

function Analytics() {
  const { snapshot } = useGrid()
  const metrics = snapshot?.metrics

  const metricValue = (value?: number) =>
    value === undefined ? '--' : String(value)

  return (
    <div className="dashboard analytics-page">
      <div className="welcome-section">
        <h2>Grid Analytics</h2>
        <p>
          Monitor telemetry ingestion performance, system errors
          and energy generation versus demand.
        </p>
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

      <div className="analytics-chart-section">
        <EnergyChart />
      </div>
    </div>
  )
}

export default Analytics
