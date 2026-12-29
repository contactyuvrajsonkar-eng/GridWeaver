
import { useState } from 'react'
import Dashboard from './pages/Dashboard'
import LiveMap from './pages/LiveMap'
import { GridProvider, useGrid } from './context/GridContext'
import './App.css'

function AppContent() {
  const [activePage, setActivePage] = useState('dashboard')
  const { snapshot, loading, error } = useGrid()

  const isConnected = snapshot !== null && error === null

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

          <button
            className={`nav-link ${activePage === 'dashboard' ? 'active' : ''}`}
            onClick={() => setActivePage('dashboard')}
          >
            <span>▦</span>
            Dashboard
          </button>

          <button
            className={`nav-link ${activePage === 'map' ? 'active' : ''}`}
            onClick={() => setActivePage('map')}
          >
            <span>⌖</span>
            Live Map
          </button>
        </div>

        <div className="sidebar-bottom">
          <div className="system-status">
            <span
              className={`status-dot ${
                isConnected ? 'connected' : 'disconnected'
              }`}
            />
            {isConnected
              ? 'System Online'
              : loading
                ? 'Connecting...'
                : 'System Offline'}
          </div>
          <p>GridWeaver v1.0</p>
        </div>
      </aside>

      <main className="main-content">
        <header className="topbar">
          <div>
            <h1>
              {activePage === 'dashboard'
                ? 'GridWeaver Dashboard'
                : 'Live Map'}
            </h1>
            <p>
              {activePage === 'dashboard'
                ? 'Real-time monitoring and management of your smart microgrid.'
                : 'Monitor microgrid locations and connected devices.'}
            </p>
          </div>

          <div className="topbar-right">
            <span className="live-indicator">
              <span
                className={`status-dot ${
                  isConnected ? 'connected' : 'disconnected'
                }`}
              />
              {isConnected ? 'LIVE' : loading ? 'CONNECTING' : 'OFFLINE'}
            </span>
          </div>
        </header>

        <section className="page-content">
          {activePage === 'dashboard' ? (
            <Dashboard />
          ) : (
            <LiveMap />
          )}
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
