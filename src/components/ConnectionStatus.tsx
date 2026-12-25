
import { useGrid } from '../context/GridContext'

function ConnectionStatus() {
  const { snapshot, loading, error } = useGrid()

  const isConnected = snapshot !== null && error === null

  const lastUpdated = snapshot?.generatedAt
    ? new Date(snapshot.generatedAt).toLocaleTimeString()
    : '--'

  return (
    <div className="connection-status-card">
      <div className="connection-status-info">
        <span
          className={`connection-dot ${
            isConnected ? 'connected' : 'disconnected'
          }`}
        />

        <div>
          <h3>
            {loading && !snapshot
              ? 'Connecting to Backend...'
              : isConnected
                ? 'Backend Connected'
                : 'Backend Disconnected'}
          </h3>

          <p>
            {isConnected
              ? 'Microgrid data connection is active'
              : error
                ? 'Unable to receive microgrid data'
                : 'Waiting for microgrid data'}
          </p>
        </div>
      </div>

      <div className="connection-last-updated">
        <span>Last Updated</span>
        <strong>{lastUpdated}</strong>
      </div>
    </div>
  )
}

export default ConnectionStatus
