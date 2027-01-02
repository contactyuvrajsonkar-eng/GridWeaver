
import { useGrid } from '../context/GridContext'

function BatteryCard() {
  const { snapshot, loading, error } = useGrid()

  const battery = snapshot?.nodes.find(
    (device) => device.deviceType === 'BATTERY'
  )

  if (loading) {
    return <div className="metric-card">Loading battery data...</div>
  }

  if (error) {
    return <div className="metric-card">Unable to load battery data: {error}</div>
  }

  if (!battery) {
    return <div className="metric-card">No battery device found.</div>
  }

  return (
    <div className="metric-card battery-card">
      <div className="metric-card-header">
        <span className="metric-icon">{'\u{1F50B}'}</span>
        <span className="metric-title">Battery Status</span>
      </div>

      <h2>{battery.batterySocPct ?? '--'}%</h2>

      <p>Device ID: {battery.deviceId}</p>
      <p>Zone: {battery.regionId}</p>

      <div className="battery-state">
        {battery.batteryState ?? 'UNKNOWN'}
      </div>

      <p>
        Battery Power: {battery.batteryPowerKw ?? '--'} kW
      </p>
    </div>
  )
}

export default BatteryCard
