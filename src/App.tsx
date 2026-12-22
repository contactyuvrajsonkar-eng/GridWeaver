
import { useState } from 'react'
import Dashboard from './pages/Dashboard'
import TransitionLog from './components/TransitionLog'
import './App.css'

function App() {
  const [activePage, setActivePage] = useState('dashboard')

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
            className={`nav-link ${activePage === 'logs' ? 'active' : ''}`}
            onClick={() => setActivePage('logs')}
          >
            <span>◷</span>
            Recent Logs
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
            <span className="status-dot"></span>
            System Online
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
                : activePage === 'logs'
                  ? 'Recent Logs'
                  : 'Live Map'}
            </h1>

            <p>
              {activePage === 'dashboard'
                ? 'Real-time monitoring and management of your smart microgrid.'
                : activePage === 'logs'
                  ? 'Monitor system transitions, device updates and important microgrid activities.'
                  : 'Monitor microgrid locations and connected devices.'}
            </p>
          </div>

          <div className="topbar-right">
            <span className="live-indicator">
              <span className="status-dot"></span>
              LIVE
            </span>
          </div>
        </header>

        <section className="page-content">
          {activePage === 'dashboard' ? (
            <Dashboard />
          ) : activePage === 'logs' ? (
            <div className="dashboard">
              <TransitionLog />
            </div>
          ) : (
            <div className="welcome-section">
              <h2>Live Map</h2>
              <p>
                Microgrid locations and device visualization will appear here.
              </p>
            </div>
          )}
        </section>
      </main>
    </div>
  )
}

export default App
