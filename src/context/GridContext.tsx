
import {
  createContext,
  useContext,
  useEffect,
  useState,
  type ReactNode,
} from 'react'

import { getGridSnapshot } from '../services/gridApi'
import type { GridSnapshot } from '../types/gridTypes'

interface GridContextType {
  snapshot: GridSnapshot | null
  loading: boolean
  error: string | null
  refreshSnapshot: () => Promise<void>
}

const GridContext = createContext<GridContextType | undefined>(undefined)

interface GridProviderProps {
  children: ReactNode
}

export function GridProvider({ children }: GridProviderProps) {
  const [snapshot, setSnapshot] = useState<GridSnapshot | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  const refreshSnapshot = async () => {
    try {
      setError(null)
      const data = await getGridSnapshot()
      setSnapshot(data)
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'Unable to load grid data'
      )
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    void refreshSnapshot()
  }, [])

  return (
    <GridContext.Provider
      value={{ snapshot, loading, error, refreshSnapshot }}
    >
      {children}
    </GridContext.Provider>
  )
}

export function useGrid() {
  const context = useContext(GridContext)

  if (!context) {
    throw new Error('useGrid must be used inside GridProvider')
  }

  return context
}
