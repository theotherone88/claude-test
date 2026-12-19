import type { ReactNode } from 'react'
import { Navigate, useLocation } from 'react-router'
import type { Customer } from './api/client'
import { useMe } from './auth'

/** Shows children only with a session; otherwise sends the user to /login and back afterwards. */
export function RequireAuth({ children }: { children: (me: Customer) => ReactNode }) {
  const me = useMe()
  const location = useLocation()
  if (me.isPending) return <p className="muted center">Loading…</p>
  if (me.isError) return <p className="error center">Could not reach the server: {me.error.message}</p>
  if (!me.data) return <Navigate to="/login" replace state={{ from: location.pathname }} />
  return children(me.data)
}
