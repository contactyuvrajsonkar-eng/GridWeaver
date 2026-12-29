
import { useState } from 'react'
import Dashboard from './pages/Dashboard'
import Analytics from './pages/Analytics'
import TransitionLog from './components/TransitionLog'
import ConnectionStatus from './components/ConnectionStatus'
import { GridProvider, useGrid } from './context/GridContext'
import './App.css'

function AppContent() {
  const [activePage, setActivePage] = useState('dashboard')
  const { snapshot, error } = useGrid()

  const isConnected = snapshot !== null && error === null

  const pageTitles: Record<string, string> = {
    dashboard: 'GridWeaver Dashboard',
    analytics: 'Grid Analytics',
    logs: 'Recent Logs',
    alerts: 'Alerts',
    map: 'Live Map',
  }

  const pageDescriptions: Record<string, string> = {
    dashboard: 'Real-time monitoring and management of your smart microgrid.',
    analytics: 'Analyze telemetry ingestion performance and energy statistics.',
    logs: 'Monitor system transitions, device updates and important microgrid activities.',
    alerts: 'Monitor battery warnings, device issues and important microgrid alerts.',
    map: 'Monitor microgrid locations and connected devices.',
  }

  const navItems = [
    { id: 'dashboard', icon: '▦', label: 'Dashboard' },
    { id: 'analytics', icon: '▥', label: 'Analytics' },
    { id: 'logs', icon: '◷', label: 'Recent Logs' },
    { id: 'alerts', icon: '⚠', label: 'Alerts' },
    { id: 'map', icon: '⌖', label: 'Live Map' },
  ]

  const alertDevices =
    snapshot?.nodes.filter(
      (device) =>
        device.connectionStatus === 'OFFLINE' ||
        device.batteryState === 'FAULT' ||
        Boolean(device.fault)
    ) ?? []

  return (
    <div className="app-layout">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-icon">G</div>
          <div>
            <h2>GridWeaver</h2>
            <span>MICROGRID CONTROL</span>
          </div>
        </div>

        <div className="nav-section">
          <p className="nav-heading">WORKSPACE</p>

          {navItems.map((item) => (
            <button
              key={item.id}
              className={`nav-link ${
                activePage === item.id ? 'active' : ''
              }`}
              onClick={() => setActivePage(item.id)}
            >
              <span>{item.icon}</span>
              {item.label}
            </button>
          ))}
        </div>

        <div className="sidebar-bottom">
          <div className="system-status">
            <span
              className={`status-dot ${
                isConnected ? 'connected' : 'disconnected'
              }`}
            />
            {isConnected ? 'System Online' : 'System Offline'}
          </div>
          <p>GridWeaver v1.0</p>
        </div>
      </aside>

      <main className="main-content">
        <header className="topbar">
          <div>
            <h1>{pageTitles[activePage]}</h1>
            <p>{pageDescriptions[activePage]}</p>
          </div>

          <div className="topbar-right">
            <span className="live-indicator">
              <span
                className={`status-dot ${
                  isConnected ? 'connected' : 'disconnected'
                }`}
              />
              {isConnected ? 'LIVE' : 'OFFLINE'}
            </span>
          </div>
        </header>

        <section className="page-content">
          {activePage === 'dashboard' && <Dashboard />}

          {activePage === 'analytics' && <Analytics />}

          {activePage === 'logs' && (
            <div className="dashboard">
              <TransitionLog />
            </div>
          )}

          {activePage === 'alerts' && (
            <div className="dashboard alerts-page">
              <div className="welcome-section">
                <h2>System Alerts</h2>
                <p>
                  Monitor battery faults, device connectivity
                  and important microgrid conditions.
                </p>
              </div>

              <div className="alerts-section">
                <div className="alert-list">
                  {!snapshot ? (
                    <div className="alert-item alert-info">
                      <div className="alert-content">
                        <h4>Waiting for backend data</h4>
                        <p>
                          Alerts will appear when backend data is available.
                        </p>
                      </div>
                    </div>
                  ) : alertDevices.length === 0 ? (
                    <div className="alert-item alert-success">
                      <span className="alert-icon">✓</span>
                      <div className="alert-content">
                        <h4>All Systems Healthy</h4>
                        <p>
                          No battery faults or offline devices detected.
                        </p>
                      </div>
                      <span className="alert-time">HEALTHY</span>
                    </div>
                  ) : (
                    alertDevices.map((device) => {
                      const isFault = device.batteryState === 'FAULT'
                      const isOffline =
                        device.connectionStatus === 'OFFLINE'

                      return (
                        <div
                          className="alert-item alert-info"
                          key={device.deviceId}
                        >
                          <span className="alert-icon">
                            {isFault ? '⚠️' : '🔌'}
                          </span>

                          <div className="alert-content">
                            <h4>
                              {isFault
                                ? 'Battery Fault'
                                : isOffline
                                  ? 'Device Offline'
                                  : 'Device Warning'}
                            </h4>

                            <p>
                              {device.deviceId} —{' '}
                              {device.fault ||
                                (isFault
                                  ? 'Battery is in FAULT state.'
                                  : 'Device connection is OFFLINE.')}
                            </p>
                          </div>

                          <span className="alert-time">ACTIVE</span>
                        </div>
                      )
                    })
                  )}
                </div>
              </div>
            </div>
          )}

          {activePage === 'map' && (
            <div className="dashboard">
              <div className="welcome-section">
                <h2>Live Map</h2>
                <p>
                  Microgrid locations and device visualization will appear here.
                </p>
              </div>
            </div>
          )}

          <ConnectionStatus />
        </section>
      </main>
    </div>
  )
}

function App() {
  return (
    <GridProvider>
      <AppContent />
    </GridProvider>
  )
}

export default App
