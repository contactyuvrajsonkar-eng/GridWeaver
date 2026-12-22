
import GridMap from '../components/GridMap'

function LiveMap() {
  return (
    <div className="live-map-page">
      <div className="welcome-section">
        <h2>Microgrid Live Map</h2>
        <p>
          Monitor solar panels, battery storage and consumer
          devices across the geographical grid.
        </p>
      </div>

      <GridMap />
    </div>
  )
}

export default LiveMap
