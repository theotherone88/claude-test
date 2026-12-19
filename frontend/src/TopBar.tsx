import { NavLink } from 'react-router'
import type { Customer } from './api/client'
import { useLogout } from './auth'
import { Brand } from './brand'

/** The bar at the top of every logged-in page: logo, navigation, who is logged in, log out. */
export function TopBar({ me }: { me: Customer }) {
  const logout = useLogout()
  return (
    <header className="topbar">
      <Brand />
      <nav>
        <NavLink to="/" end>Accounts</NavLink>
        <NavLink to="/profile">Profile</NavLink>
        <a href={`/api/customers/${me.id}/statement`} target="_blank" rel="noreferrer">PDF statement</a>
      </nav>
      <span className="who">
        <span className="muted">
          {me.firstName} {me.lastName}
          {me.role === 'ADMIN' && <span className="badge">admin</span>}
        </span>
        <button className="link" onClick={() => logout.mutate()} disabled={logout.isPending}>
          Log out
        </button>
      </span>
    </header>
  )
}
