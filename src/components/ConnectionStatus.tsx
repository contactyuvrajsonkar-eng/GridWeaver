
interface ConnectionStatusProps {
  isConnected: boolean
  lastUpdated: string
}

function ConnectionStatus({
  isConnected,
  lastUpdated,
}: ConnectionStatusProps) {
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
            {isConnected ? 'Backend Connected' : 'Backend Disconnected'}
          </h3>
          <p>
            {isConnected
              ? 'Microgrid data connection is active'
              : 'Unable to receive microgrid data'}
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
